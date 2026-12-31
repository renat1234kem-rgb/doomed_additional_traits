package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.LastStand;
import net.mattlives.doomedmatu.body.LimbData;
import net.mattlives.doomedmatu.body.WoundRecord;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.config.DoomedConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Кровавая баня.
 *  - чем меньше крови, тем больше скорость, скорость атаки и сила атаки;
 *  - в last stand тело частично лечится (не чаще раза в LAST_STAND_COOLDOWN_TICKS);
 *  - слабые дебаффы Doomed и удержание сознания делаются миксинами;
 *  - мозг при этом умирает ровно так же, как без черты: ниже хранится сознание, которое было бы без неё.
 */
public final class BloodBath {
    // --- настройки ---
    private static final float FULL_BLOOD = 5.0F;
    /** При каком объёме крови бонусы максимальны (литры). */
    private static final float MAX_BONUS_BLOOD = 2.0F;
    private static final double SPEED_BONUS = 0.35;
    private static final double ATTACK_SPEED_BONUS = 0.40;
    private static final double ATTACK_DAMAGE_BONUS = 0.40;
    private static final long LAST_STAND_COOLDOWN_TICKS = 5 * 60 * 20L;
    private static final float BLEED_LEFT = 0.25F; // закрывается 75%
    /** Сознание, которое держится при одной причине потери сознания. */
    private static final float BB_CONSCIOUSNESS = 35.0F;

    private static final UUID SPEED_ID = UUID.fromString("5d0f3c1a-7a21-4a7e-9b11-0b10d0ba7a01");
    private static final UUID ATTACK_SPEED_ID = UUID.fromString("5d0f3c1a-7a21-4a7e-9b11-0b10d0ba7a02");
    private static final UUID ATTACK_DAMAGE_ID = UUID.fromString("5d0f3c1a-7a21-4a7e-9b11-0b10d0ba7a03");

    private static final Map<UUID, Long> LAST_HEAL = new ConcurrentHashMap<>();

    /** {сознание без черты, сознание после удержания}. */
    private static final Map<DoomedData, float[]> NATURAL = new WeakHashMap<>();

    private BloodBath() {
    }

    /**
     * Какое сознание было бы у игрока без Кровавой бани. По нему Doomed считает и само сознание на следующем тике,
     * и урон мозгу; всё остальное (движение, экран, лечение) видит удержанное значение.
     */
    public static float naturalConsciousness(DoomedData d) {
        float current = d.getConsciousness();
        float[] n = NATURAL.get(d);
        if (n == null || !AddTraits.active(d, AddTrait.BLOOD_BATH)) {
            return current;
        }
        // между тиками сознание поменял кто-то другой (взрыв, ловушка, стимулятор)
        if (current > n[1]) {
            return Math.min(100.0F, n[0] + current - n[1]);
        }
        return current < n[1] ? Math.min(n[0], current) : n[0];
    }

    public static void rememberConsciousness(DoomedData d, float natural, float held) {
        NATURAL.put(d, new float[] {natural, held});
    }

    public static void forgetConsciousness(DoomedData d) {
        NATURAL.remove(d);
    }

    public static void forget(UUID id) {
        LAST_HEAL.remove(id);
    }

    /** Раз в секунду. */
    public static void tick(ServerPlayer sp, DoomedData d) {
        boolean on = AddTraits.active(d, AddTrait.BLOOD_BATH);
        if (!on) {
            if (AddTraits.has(AddTraits.mask2(d), AddTrait.BLOOD_BATH) || hasOurModifiers(sp)) {
                setMod(sp, Attributes.MOVEMENT_SPEED, SPEED_ID, 0.0);
                setMod(sp, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID, 0.0);
                setMod(sp, Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE_ID, 0.0);
            }
            return;
        }
        float loss = Math.max(0.0F, Math.min(1.0F, (FULL_BLOOD - d.getBloodVolume()) / (FULL_BLOOD - MAX_BONUS_BLOOD)));
        setMod(sp, Attributes.MOVEMENT_SPEED, SPEED_ID, SPEED_BONUS * loss);
        setMod(sp, Attributes.ATTACK_SPEED, ATTACK_SPEED_ID, ATTACK_SPEED_BONUS * loss);
        setMod(sp, Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE_ID, ATTACK_DAMAGE_BONUS * loss);

        if (LastStand.active(sp, d)) {
            long now = sp.server.getTickCount();
            Long last = LAST_HEAL.get(sp.getUUID());
            if (last == null || now - last >= LAST_STAND_COOLDOWN_TICKS) {
                LAST_HEAL.put(sp.getUUID(), now);
                lastStandHeal(sp, d);
            }
        }
    }

    /**
     * Сколько независимых причин потери сознания сейчас действует (каждая сама по себе повалила бы обычного игрока).
     * Пороги совпадают с теми, при которых Doomed опускает сознание ниже ~35.
     */
    public static int consciousnessReasons(DoomedData d) {
        int n = 0;
        boolean arrest = d.isInCardiacArrest();
        if (arrest) {
            n++;
        }
        if (d.getSpO2() < 70.0F) {
            n++;
        }
        if (d.getPainShock() > 0.66F || d.getPain() > 95.0F) {
            n++;
        }
        float grace = (float) DoomedConfig.graceFunctionalBlood();
        float knock = (float) DoomedConfig.knockoutBlood();
        float slope = 40.0F / Math.max(0.01F, grace - knock);
        if (20.0F + slope * (d.getBloodVolume() - knock) < BB_CONSCIOUSNESS) {
            n++;
        }
        if (!arrest && d.getSystolicBP() < 60.0F) {
            n++;
        }
        if (d.getBrain() < BB_CONSCIOUSNESS) {
            n++;
        }
        if (100.0F - d.getSedation() < BB_CONSCIOUSNESS) {
            n++;
        }
        if (Math.max(d.getLimb(BodyPart.HEAD).getMuscleHealth() * 1.6F, 20.0F) < BB_CONSCIOUSNESS) {
            n++;
        }
        if (150.0F - d.getSicknessAmount() < BB_CONSCIOUSNESS) {
            n++;
        }
        if (100.0F - d.getRadiationSickness() * 0.7F < BB_CONSCIOUSNESS) {
            n++;
        }
        return n;
    }

    /** Минимум сознания: 35 при одной причине, дальше -10 за каждую следующую (не ниже 0). -1, если причин нет. */
    public static float consciousnessFloor(DoomedData d) {
        int n = consciousnessReasons(d);
        return n <= 0 ? -1.0F : Math.max(0.0F, BB_CONSCIOUSNESS - 10.0F * (n - 1));
    }

    private static boolean hasOurModifiers(ServerPlayer sp) {
        AttributeInstance a = sp.getAttribute(Attributes.MOVEMENT_SPEED);
        return a != null && a.getModifier(SPEED_ID) != null;
    }

    private static void setMod(ServerPlayer sp, Attribute attribute, UUID id, double amount) {
        AttributeInstance inst = sp.getAttribute(attribute);
        if (inst == null) {
            return;
        }
        AttributeModifier existing = inst.getModifier(id);
        if (amount < 0.01) {
            if (existing != null) {
                inst.removeModifier(id);
            }
            return;
        }
        if (existing != null && Math.abs(existing.getAmount() - amount) <= 0.02) {
            return;
        }
        if (existing != null) {
            inst.removeModifier(id);
        }
        inst.addTransientModifier(new AttributeModifier(id, "dta_blood_bath", amount, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    /**
     * Last stand: сердце запускается, кровь не ниже 3 л, кровотечения (и внутренние) закрываются на 75%, инфекции и сепсис
     * лечатся, насыщение крови не ниже 70%, кожа и мышцы +15, температура в безопасных пределах, фибрилляция и отравление снимаются.
     * Переломы и отрубленные конечности остаются как есть.
     */
    private static void lastStandHeal(ServerPlayer sp, DoomedData d) {
        d.setInCardiacArrest(false);
        d.setFibrillation(0.0F);
        d.setFibrillationForced(false);
        if (d.getBloodVolume() < 3.0F) {
            d.setBloodVolume(3.0F);
        }
        for (BodyPart part : BodyPart.VALUES) {
            LimbData limb = d.getLimb(part);
            limb.setBleed(limb.getBleed() * BLEED_LEFT);
            limb.setInternalBleed(limb.getInternalBleed() * BLEED_LEFT);
            for (WoundRecord w : limb.getWounds()) {
                w.setBleeding(w.bleeding() * BLEED_LEFT);
                w.setInternalBleeding(w.internalBleeding() * BLEED_LEFT);
            }
            limb.setInfection(0.0F);
            limb.setInfected(false);
            limb.setSkinHealth(Math.min(100.0F, limb.getSkinHealth() + 15.0F));
            limb.setMuscleHealth(Math.min(100.0F, limb.getMuscleHealth() + 15.0F));
        }
        d.setSepsis(0.0F);
        d.setSepsisRigor(0.0F);
        if (d.getSpO2() < 80.0F) {
            d.setSpO2(80.0F);
        }
        if (d.getRedCellFraction() < 0.70F) {
            d.setRedCellFraction(0.70F);
        }
        if (d.getBodyTemp() < 30.0F) {
            d.setBodyTemp(31.0F);
        } else if (d.getBodyTemp() > 40.0F) {
            d.setBodyTemp(39.9F);
        }
        d.setSicknessAmount(0.0F);
        d.setVenomTotal(0.0F);
        d.setVenomCurrent(0.0F);
        DoomedDataUtil.sync(sp);
        sp.displayClientMessage(Component.literal("Тело горит. Ты ещё не закончил."), true);
    }
}
