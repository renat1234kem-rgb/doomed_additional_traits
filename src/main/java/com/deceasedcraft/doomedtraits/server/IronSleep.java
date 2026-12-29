package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.WeakHashMap;

/** Железный сон: без «только что встал», а крепкая дрёма на полу даёт ту же бодрость, что и ночь в кровати. */
public final class IronSleep {
    private static final float DEEP_SLEEP_START = 35.0F;
    private static final float DEEP_SLEEP_END = 90.0F;
    /** Doomed даёт после дрёмы 20-90 с разбитости; больше 90 бывает только после кошмара, его не трогаем. */
    private static final float GROGGY_MAX = 90.0F;
    private static final float BED_VIGOR_SECONDS = 180.0F;
    private static final float EXTRA_VIGOR_SECONDS = 300.0F;

    /** Энергия в момент, когда игрок лёг вздремнуть. */
    private static final Map<DoomedData, Float> NAP_START = new WeakHashMap<>();

    private IronSleep() {
    }

    /** До тика энергии Doomed. Возвращает true, если в этом тике игрок просыпается после дрёмы. */
    public static boolean beforeTick(ServerPlayer sp, DoomedData d) {
        if (d.isNapping() && !d.wasNapping() && !sp.isSleeping()) {
            NAP_START.put(d, d.getEnergy());
        }
        return d.wasNapping() && !d.isNapping();
    }

    /** После тика, в котором игрок проснулся. */
    public static void afterWake(ServerPlayer sp, DoomedData d) {
        Float start = NAP_START.remove(d);
        if (!AddTraits.active(d, AddTrait.IRON_SLEEP)) {
            return;
        }
        if (d.getBadSleepAmount() <= GROGGY_MAX) {
            d.setBadSleepAmount(0.0F);
        }
        if (start != null && start <= DEEP_SLEEP_START && d.getEnergy() >= DEEP_SLEEP_END) {
            d.refreshCaffeinated(BED_VIGOR_SECONDS);
            d.setCaffeinated(d.getCaffeinated() + EXTRA_VIGOR_SECONDS);
            sp.displayClientMessage(Component.translatable("doomed_traits_additions.iron_sleep.rested"), true);
        }
    }
}
