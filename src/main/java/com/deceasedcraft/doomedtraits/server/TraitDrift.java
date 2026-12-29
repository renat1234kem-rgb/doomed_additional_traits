package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.LimbData;
import net.mattlives.doomedmatu.body.WoundRecord;
import net.mattlives.doomedmatu.capability.DoomedData;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Черты, которые меняют СКОРОСТЬ изменения показателей Doomed. Вместо миксина в каждый обработчик сравниваем значение
 * с прошлым тиком: так учитываются все источники сразу (еда, голод, черви, активированный уголь, естественный спад).
 */
public final class TraitDrift {
    private static final float ANOREXIA_GAIN = 0.5F;
    private static final float ANOREXIA_LOSS = 1.5F;
    private static final float IRON_STOMACH_CURE = 1.5F;
    /** Быстрая свёртываемость: какая доля кровотечения остаётся через секунду. */
    private static final float CLOT_LEFT = 0.99F;
    private static final float CLOT_INTERNAL_LEFT = 0.995F;

    private record Snapshot(float weight, float sickness, float venom) {
    }

    private static final Map<DoomedData, Snapshot> LAST = new WeakHashMap<>();

    private TraitDrift() {
    }

    public static void forget(DoomedData d) {
        LAST.remove(d);
    }

    /** Каждый тик: анорексия (вес) и железный желудок (выздоровление от отравления). */
    public static void tick(DoomedData d) {
        boolean anorexia = AddTraits.active(d, AddTrait.ANOREXIA);
        boolean iron = AddTraits.active(d, AddTrait.IRON_STOMACH);
        if (!anorexia && !iron) {
            LAST.remove(d);
            return;
        }
        Snapshot prev = LAST.get(d);
        if (prev != null) {
            float delta = d.getWeightOffset() - prev.weight;
            if (anorexia && delta != 0.0F) {
                d.setWeightOffset(prev.weight + delta * (delta > 0.0F ? ANOREXIA_GAIN : ANOREXIA_LOSS));
            }
            if (iron) {
                float sickness = prev.sickness - d.getSicknessAmount();
                if (sickness > 0.0F) {
                    d.setSicknessAmount(Math.max(0.0F, prev.sickness - sickness * IRON_STOMACH_CURE));
                }
                float venom = prev.venom - d.getVenomTotal();
                if (venom > 0.0F) {
                    d.setVenomTotal(Math.max(0.0F, prev.venom - venom * IRON_STOMACH_CURE));
                }
            }
        }
        LAST.put(d, new Snapshot(d.getWeightOffset(), d.getSicknessAmount(), d.getVenomTotal()));
    }

    /** Раз в секунду: Быстрая свёртываемость понемногу останавливает любое кровотечение. */
    public static void clot(DoomedData d) {
        if (!AddTraits.active(d, AddTrait.FAST_CLOTTING)) {
            return;
        }
        for (BodyPart part : BodyPart.VALUES) {
            LimbData limb = d.getLimb(part);
            if (limb.getBleed() > 0.0F) {
                limb.setBleed(limb.getBleed() * CLOT_LEFT);
            }
            if (limb.getInternalBleed() > 0.0F) {
                limb.setInternalBleed(limb.getInternalBleed() * CLOT_INTERNAL_LEFT);
            }
            for (WoundRecord w : limb.getWounds()) {
                w.setBleeding(w.bleeding() * CLOT_LEFT);
                w.setInternalBleeding(w.internalBleeding() * CLOT_INTERNAL_LEFT);
            }
        }
    }
}
