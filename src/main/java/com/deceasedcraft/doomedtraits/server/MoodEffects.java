package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CFxPacket;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * Временные «надстройки» над состоянием Doomed, которые не ломают настоящие значения:
 *  - временный сдвиг настроения (депрессивный провал): прибавляется к итоговому настроению и потом пропадает,
 *    а настоящее настроение всё это время продолжает меняться как обычно;
 *  - жажда убийства: растёт давление и пульс, слегка болит, пока игрок кого-нибудь не убьёт.
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MoodEffects {
    private record TempMood(float amount, long untilTick) {
    }

    private static final class Bloodlust {
        long startTick;
        long endTick;
        float level; // 0..1
        boolean warned1;
        boolean warned2;
        long lastHint;
    }

    private static final Map<DoomedData, TempMood> TEMP_MOOD = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<DoomedData, Bloodlust> BLOODLUST = Collections.synchronizedMap(new WeakHashMap<>());
    /** Штраф настроения от накопившейся никотиновой ломки. */
    private static final Map<DoomedData, Float> CRAVING = Collections.synchronizedMap(new WeakHashMap<>());

    // --- жажда убийства: настройки ---
    /** За сколько секунд эффекты разгоняются до максимума. */
    private static final float BLOODLUST_RAMP_SECONDS = 240.0F;
    /** Максимум адреналина (0..100), который держит жажда: заметно ускоряет пульс и давление, но не убивает сама. */
    private static final float BLOODLUST_ADRENALINE_MAX = 70.0F;
    private static final float BLOODLUST_PAIN_MIN = 4.0F;
    private static final float BLOODLUST_PAIN_MAX = 16.0F;
    /** Предупреждения (секунды с начала). */
    private static final int WARN_1_SECONDS = 180;
    private static final int WARN_2_SECONDS = 270;
    /** Если игнорировать жажду так долго - начнётся фибрилляция (false = никогда не убивает). */
    private static final boolean BLOODLUST_LETHAL = true;
    private static final int LETHAL_SECONDS = 360;
    /** Максимальная длина эффекта (только визуальная часть на клиенте). */
    private static final int BLOODLUST_MAX_TICKS = (LETHAL_SECONDS + 20) * 20;

    private MoodEffects() {
    }

    private static long now() {
        MinecraftServer s = ServerLifecycleHooks.getCurrentServer();
        return s == null ? 0L : s.getTickCount();
    }

    // ---------- временное настроение ----------

    public static void addTempMood(DoomedData d, float amount, int ticks) {
        TEMP_MOOD.put(d, new TempMood(amount, now() + ticks));
    }

    public static void setCravingPenalty(DoomedData d, float penalty) {
        if (penalty > 0.0F) {
            CRAVING.put(d, penalty);
        } else {
            CRAVING.remove(d);
        }
    }

    /** Все наши надстройки над итоговым настроением. Вызывается из миксина на setMood. */
    public static float moodOffset(DoomedData d) {
        return tempMoodOffset(d) - CRAVING.getOrDefault(d, 0.0F);
    }

    private static float tempMoodOffset(DoomedData d) {
        TempMood t = TEMP_MOOD.get(d);
        if (t == null) {
            return 0.0F;
        }
        if (now() >= t.untilTick()) {
            TEMP_MOOD.remove(d);
            return 0.0F;
        }
        return t.amount();
    }

    // ---------- жажда убийства ----------

    public static boolean startBloodlust(ServerPlayer sp, DoomedData d) {
        if (BLOODLUST.containsKey(d)) {
            return false;
        }
        Bloodlust b = new Bloodlust();
        b.startTick = now();
        b.endTick = b.startTick + BLOODLUST_MAX_TICKS;
        b.lastHint = b.startTick;
        BLOODLUST.put(d, b);
        ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new S2CFxPacket(S2CFxPacket.BLOODLUST, BLOODLUST_MAX_TICKS, 1));
        sp.displayClientMessage(Component.literal("Тебя накрывает жгучее желание кого-нибудь убить. Игрока, зомби, зверя - неважно. Станет легче, только когда это случится."), false);
        sp.displayClientMessage(Component.literal("Тебе нужно кого-нибудь убить."), true);
        return true;
    }

    public static void endBloodlust(ServerPlayer sp, DoomedData d, boolean killed) {
        if (BLOODLUST.remove(d) == null) {
            return;
        }
        ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new S2CFxPacket(S2CFxPacket.BLOODLUST, 0, 0));
        if (killed) {
            d.addHappiness(6.0F);
            sp.displayClientMessage(Component.literal("Стало легче."), true);
        } else {
            sp.displayClientMessage(Component.literal("Желание медленно отступает."), true);
        }
    }

    public static void forget(DoomedData d) {
        BLOODLUST.remove(d);
        TEMP_MOOD.remove(d);
        CRAVING.remove(d);
    }

    /**
     * Раз в секунду: растим уровень жажды убийства, поддерживаем адреналин (его пульс и давление Doomed считает сам),
     * слегка поднимаем боль и напоминаем игроку, что происходит. Прямо в пульс и давление мы не лезем.
     */
    public static void tickSecond(ServerPlayer sp, DoomedData d) {
        Bloodlust b = BLOODLUST.get(d);
        if (b == null) {
            return;
        }
        long t = now();
        long elapsed = (t - b.startTick) / 20;
        b.level = Math.min(1.0F, elapsed / BLOODLUST_RAMP_SECONDS);

        d.setAdrenaline(Math.max(d.getAdrenaline(), BLOODLUST_ADRENALINE_MAX * b.level));
        float pain = BLOODLUST_PAIN_MIN + (BLOODLUST_PAIN_MAX - BLOODLUST_PAIN_MIN) * b.level;
        for (BodyPart part : new BodyPart[]{BodyPart.HEAD, BodyPart.THORAX}) {
            d.getLimb(part).setPain(Math.max(d.getLimb(part).getPain(), pain));
        }

        // Напоминание: сначала часто (каждые 6 с), потом реже
        long gap = elapsed < 90 ? 6 : 15;
        if ((t - b.lastHint) / 20 >= gap) {
            b.lastHint = t;
            String text = elapsed < 90 ? "Тебе нужно кого-нибудь убить."
                : elapsed < WARN_1_SECONDS ? "Сердце бьётся всё сильнее. Нужно кого-нибудь убить."
                : "Тебе плохо. Убей кого-нибудь, пока не поздно.";
            sp.displayClientMessage(Component.literal(text), true);
        }
        if (!b.warned1 && elapsed >= WARN_1_SECONDS) {
            b.warned1 = true;
            sp.displayClientMessage(Component.literal("Сердце колотится всё сильнее. Если не убить кого-нибудь, станет совсем плохо."), false);
        }
        if (!b.warned2 && elapsed >= WARN_2_SECONDS) {
            b.warned2 = true;
            sp.displayClientMessage(Component.literal("В груди стучит, дышать тяжело. Ещё немного, и сердце не выдержит."), false);
        }
        if (elapsed >= LETHAL_SECONDS) {
            if (BLOODLUST_LETHAL) {
                d.tryStartFibrillation(true);
                sp.displayClientMessage(Component.literal("Сердце сбилось с ритма."), false);
            }
            endBloodlust(sp, d, false);
        }
    }

    /** Любое убийство (игрок, зомби, животное) снимает жажду. */
    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer killer && event.getEntity() != killer) {
            DoomedDataUtil.get(killer).ifPresent(d -> endBloodlust(killer, d, true));
        }
    }
}
