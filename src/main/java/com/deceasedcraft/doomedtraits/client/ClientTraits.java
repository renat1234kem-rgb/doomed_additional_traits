package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import net.mattlives.doomedmatu.client.ClientDoomedData;

/** Наши черты на клиенте (приходят пакетом S2CMask2Packet). */
public final class ClientTraits {
    private static volatile int mask2;

    private ClientTraits() {
    }

    public static void set(int m) {
        mask2 = m;
    }

    public static void reset() {
        mask2 = 0;
    }

    public static boolean has(AddTrait t) {
        return AddTraits.has(mask2, t) && (ClientDoomedData.getTraits() & AddTraits.COST_MARKER) != 0;
    }
}
