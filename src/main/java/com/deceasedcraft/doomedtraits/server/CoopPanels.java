package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CCoopPacket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.body.BodyPart;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Совместное лечение: пока у пациента и его доктора открыта панель здоровья, они видят курсоры друг друга,
 * а занятые части тела помечены значком (см. TreatmentLocks).
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CoopPanels {
    private static final Set<UUID> OPEN = ConcurrentHashMap.newKeySet();
    /** Последнее отправленное «занято» по каждому пациенту (чтобы слать только изменения). */
    private static final Map<UUID, String> LAST_BUSY = new HashMap<>();

    private CoopPanels() {
    }

    private static void send(ServerPlayer to, S2CCoopPacket p) {
        ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> to), p);
    }

    /** Остальные участники лечения: пациент и все его доктора, кроме самого sp. */
    private static List<ServerPlayer> others(ServerPlayer sp) {
        ServerPlayer patient = DoctorView.patientOf(sp);
        if (patient == null) {
            patient = sp; // sp сам пациент
        }
        List<ServerPlayer> out = new ArrayList<>();
        if (patient != sp) {
            out.add(patient);
        }
        for (ServerPlayer d : DoctorView.doctorsOf(patient)) {
            if (d != sp) {
                out.add(d);
            }
        }
        return out;
    }

    public static void setOpen(ServerPlayer sp, boolean open) {
        if (open) {
            OPEN.add(sp.getUUID());
            ServerPlayer patient = DoctorView.patientOf(sp);
            pushBusy(patient != null ? patient : sp);
        } else if (OPEN.remove(sp.getUUID())) {
            for (ServerPlayer o : others(sp)) {
                send(o, S2CCoopPacket.gone(sp.getUUID()));
            }
        }
    }

    /** Курсор sp на панели: пересылаем тем, у кого панель тоже открыта. */
    public static void cursor(ServerPlayer sp, float x, float y) {
        if (!OPEN.contains(sp.getUUID()) || !Float.isFinite(x) || !Float.isFinite(y)) {
            return;
        }
        float cx = Math.max(-100.0F, Math.min(2000.0F, x));
        float cy = Math.max(-100.0F, Math.min(2000.0F, y));
        S2CCoopPacket p = S2CCoopPacket.cursor(sp.getUUID(), sp.getGameProfile().getName(), cx, cy);
        for (ServerPlayer o : others(sp)) {
            if (OPEN.contains(o.getUUID())) {
                send(o, p);
            }
        }
    }

    /** Доктор и пациент больше не связаны: убираем курсоры друг у друга. */
    public static void cursorsGone(ServerPlayer doctor, ServerPlayer patient) {
        send(patient, S2CCoopPacket.gone(doctor.getUUID()));
        send(doctor, S2CCoopPacket.gone(patient.getUUID()));
    }

    /** Рассылает пациенту и его докторам, какие части тела сейчас лечат. */
    public static void pushBusy(ServerPlayer patient) {
        S2CCoopPacket p = S2CCoopPacket.busy(TreatmentLocks.active(patient.getUUID(), patient.server.getTickCount()));
        send(patient, p);
        for (ServerPlayer d : DoctorView.doctorsOf(patient)) {
            send(d, p);
        }
    }

    private static String key(Map<BodyPart, String> busy) {
        StringBuilder sb = new StringBuilder();
        busy.forEach((part, who) -> sb.append(part.ordinal()).append(':').append(who).append(';'));
        return sb.toString();
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        MinecraftServer server = event.getServer();
        if (event.phase != TickEvent.Phase.END || server == null || server.getTickCount() % 10 != 0) {
            return;
        }
        long now = server.getTickCount();
        List<UUID> patients = new ArrayList<>(TreatmentLocks.prune(now));
        for (UUID id : LAST_BUSY.keySet()) {
            if (!patients.contains(id)) {
                patients.add(id);
            }
        }
        for (UUID id : patients) {
            ServerPlayer patient = server.getPlayerList().getPlayer(id);
            String key = patient == null ? "" : key(TreatmentLocks.active(id, now));
            if (key.equals(LAST_BUSY.getOrDefault(id, ""))) {
                continue;
            }
            if (key.isEmpty()) {
                LAST_BUSY.remove(id);
            } else {
                LAST_BUSY.put(id, key);
            }
            if (patient != null) {
                pushBusy(patient);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            if (OPEN.remove(sp.getUUID())) {
                for (ServerPlayer o : others(sp)) {
                    send(o, S2CCoopPacket.gone(sp.getUUID()));
                }
            }
            TreatmentLocks.forget(sp.getUUID());
            LAST_BUSY.remove(sp.getUUID());
        }
    }
}
