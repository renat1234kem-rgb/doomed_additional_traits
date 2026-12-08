package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;

/** Наши черты на клиенте (приходят пакетом S2CMask2Packet). */
public final class ClientTraits {
    private static volatile int mask2;

    private ClientTraits() {
    }

    public static void set(int m) {
        if (m != mask2) {
            com.deceasedcraft.doomedtraits.DoomedTraitsAdditions.LOGGER.debug("[DTA] active additional traits (client): {}", Integer.toBinaryString(m));
        }
        mask2 = m;
    }

    public static void reset() {
        mask2 = 0;
    }

    public static boolean has(AddTrait t) {
        return AddTraits.has(mask2, t);
    }
}
