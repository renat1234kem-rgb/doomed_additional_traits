package com.deceasedcraft.doomedtraits;

/**
 * Наши дополнительные недостатки. Цена отрицательная, как у недостатков Doomed
 * (отрицательная цена = даёт очки).
 *
 * Биты маски берутся с верхнего конца (30, 29, 28, ...), чтобы не пересечься с
 * чертами самого Doomed, которые занимают нижние биты (0..21 в версии 0.4.7.3).
 * Бит 31 использовать нельзя: Doomed отвергает отрицательные маски.
 */
public enum AddTrait {
    LACTOSE_INTOLERANCE("lactose_intolerance", -1),
    DEMENTIA("dementia", -3),
    SOCIOPHOBIA("sociophobia", -2),
    VEGETARIAN("vegetarian", -3),
    ANOREXIA("anorexia", -4);

    private static final int TOP_BIT = 30;

    private final String id;
    private final int cost;

    AddTrait(String id, int cost) {
        this.id = id;
        this.cost = cost;
    }

    public String id() {
        return id;
    }

    /** Отрицательное число: сколько очков этот недостаток даёт. */
    public int cost() {
        return cost;
    }

    public int bit() {
        return 1 << (TOP_BIT - ordinal());
    }

    public String titleKey() {
        return DoomedTraitsAdditions.MOD_ID + ".trait." + id + ".title";
    }

    public String blurbKey() {
        return DoomedTraitsAdditions.MOD_ID + ".trait." + id + ".blurb";
    }

    public String effectKey() {
        return DoomedTraitsAdditions.MOD_ID + ".trait." + id + ".effect";
    }
}
