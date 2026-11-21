package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.LastStand;
import net.mattlives.doomedmatu.body.LimbData;
import net.mattlives.doomedmatu.body.WoundRecord;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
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
 *  - слабые дебаффы Doomed и сознание при остановке сердца делаются миксинами.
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

    private static final UUID SPEED_ID = UUID.fromString("5d0f3c1a-7a21-4a7e-9b11-0b10d0ba7a01");
    private static final UUID ATTACK_SPEED_ID = UUID.fromString("5d0f3c1a-7a21-4a7e-9b11-0b10d0ba7a02");
    private static final UUID ATTACK_DAMAGE_ID = UUID.fromString("5d0f3c1a-7a21-4a7e-9b11-0b10d0ba7a03");

    private static final Map<UUID, Long> LAST_HEAL = new ConcurrentHashMap<>();

    private BloodBath() {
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
        if (d.getSpO2() < 70.0F) {
            d.setSpO2(70.0F);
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
