package com.deceasedcraft.doomedtraits.server;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.body.BodyPart;
import net.minecraft.server.level.ServerPlayer;

/**
 * «Эту часть тела уже лечат»: пока один игрок занимается частью тела пациента, второй её лечить не начнёт.
 * Блокировка ставится при начале лечения, продлевается пока идут действия лечащего и сама истекает через пару секунд.
 */
public final class TreatmentLocks {
    private static final long START_TICKS = 100L;
    private static final long TOUCH_TICKS = 80L;

    private record Lock(UUID healer, String name, long until) {
    }

    private static final Map<UUID, Map<BodyPart, Lock>> LOCKS = new ConcurrentHashMap<>();

    private TreatmentLocks() {
    }

    /** null = часть свободна (и теперь занята healer-ом), иначе ник того, кто ею уже занимается. */
    public static String acquire(ServerPlayer healer, ServerPlayer patient, BodyPart part) {
        if (part == null) {
            return null;
        }
        long now = patient.server.getTickCount();
        Map<BodyPart, Lock> m = LOCKS.computeIfAbsent(patient.getUUID(), k -> new EnumMap<>(BodyPart.class));
        Lock l = m.get(part);
        if (l != null && l.until() > now && !l.healer().equals(healer.getUUID())) {
            return l.name();
        }
        m.put(part, new Lock(healer.getUUID(), healer.getGameProfile().getName(), now + START_TICKS));
        return null;
    }

    /** healer продолжает заниматься пациентом: продлеваем его блокировки. */
    public static void touch(ServerPlayer healer, ServerPlayer patient) {
        Map<BodyPart, Lock> m = LOCKS.get(patient.getUUID());
        if (m == null) {
            return;
        }
        long until = patient.server.getTickCount() + TOUCH_TICKS;
        m.replaceAll((part, l) -> l.healer().equals(healer.getUUID()) && l.until() > patient.server.getTickCount() && l.until() < until
            ? new Lock(l.healer(), l.name(), until) : l);
    }

    /** Занятые сейчас части тела пациента: часть -> ник. */
    public static Map<BodyPart, String> active(UUID patient, long now) {
        Map<BodyPart, String> out = new EnumMap<>(BodyPart.class);
        Map<BodyPart, Lock> m = LOCKS.get(patient);
        if (m != null) {
            m.forEach((part, l) -> {
                if (l.until() > now) {
                    out.put(part, l.name());
                }
            });
        }
        return out;
    }

    /** Убирает истёкшие блокировки и возвращает пациентов, у которых они ещё есть. */
    public static List<UUID> prune(long now) {
        List<UUID> busy = new ArrayList<>();
        LOCKS.entrySet().removeIf(e -> {
            e.getValue().values().removeIf(l -> l.until() <= now);
            if (!e.getValue().isEmpty()) {
                busy.add(e.getKey());
            }
            return e.getValue().isEmpty();
        });
        return busy;
    }

    public static void forget(UUID player) {
        LOCKS.remove(player);
        LOCKS.values().forEach(m -> m.values().removeIf(l -> l.healer().equals(player)));
    }
}
