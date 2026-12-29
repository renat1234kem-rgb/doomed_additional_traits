package com.deceasedcraft.doomedtraits.net;

/** Мини-игры на реакцию во время галлюцинаций. */
public enum QteType {
    /** Оружие у виска: повторить комбинацию клавиш. */
    GUN(130),
    /** Пауки под кожей: быстро жать A и D по очереди. */
    SPIDERS(120),
    /** Сбой сердца: нажимать пробел в такт. */
    HEART(130);

    public final int ticks;

    QteType(int ticks) {
        this.ticks = ticks;
    }
}
