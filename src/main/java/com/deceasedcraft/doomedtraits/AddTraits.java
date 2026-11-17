package com.deceasedcraft.doomedtraits;

import net.mattlives.doomedmatu.body.DoomedMode;
import net.mattlives.doomedmatu.body.Trait;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.config.DoomedConfig;

/** Общие проверки масок и «действует ли черта на этом игроке». */
public final class AddTraits {
    public static final int OUR_MASK = computeMask();

    /** Слабоумие: на сколько уровней ниже интеллект (старт 10 -> 6). */
    public static final int DEMENTIA_INT_LEVELS = 4;
    /** Множитель опыта интеллекта при слабоумии (-25%). */
    public static final float DEMENTIA_XP_MULT = 0.75F;
    /** Анорексия: на сколько уровней ниже сила и стойкость (старт 10 -> 8). */
    public static final int ANOREXIA_LEVELS = 2;

    private AddTraits() {
    }

    private static int computeMask() {
        int m = 0;
        for (AddTrait t : AddTrait.values()) {
            m |= t.bit();
        }
        return m;
    }

    public static boolean has(int mask, AddTrait t) {
        return (mask & t.bit()) != 0;
    }

    /** Сумма цен выбранных наших черт (отрицательная, т.к. это недостатки). */
    public static int cost(int mask) {
        int sum = 0;
        for (AddTrait t : AddTrait.values()) {
            if (has(mask, t)) {
                sum += t.cost();
            }
        }
        return sum;
    }

    /** Слабоумие нельзя брать вместе с «Сообразительностью» (Trait.BRIGHT). */
    public static boolean conflicts(int mask) {
        return has(mask, AddTrait.DEMENTIA) && (mask & Trait.BRIGHT.bit()) != 0;
    }

    /**
     * Действует ли черта: те же условия, что Doomed использует для своих черт
     * (режим DEFAULT, черты включены, маска валидна), плюс «черты уже выбраны».
     */
    public static boolean active(DoomedData d, AddTrait t) {
        if (d == null || !d.isTraitsChosen() || d.getMode() != DoomedMode.DEFAULT) {
            return false;
        }
        int mask = d.getTraits();
        if (!has(mask, t)) {
            return false;
        }
        try {
            if (!DoomedConfig.traitsEnabled()) {
                return false;
            }
        } catch (Throwable ignored) {
            // конфиг ещё не загружен (клиент до входа в мир) - считаем, что включено
        }
        return Trait.valid(mask);
    }
}
