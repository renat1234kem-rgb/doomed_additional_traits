package com.deceasedcraft.doomedtraits.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Клиентские настройки (файл config/doomed_traits_additions-client.toml). */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue FOXY_JUMPSCARE;
    public static final ForgeConfigSpec.BooleanValue BLIND_HIDES_DISTANT_HORIZONS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        FOXY_JUMPSCARE = b.comment("Шуточный режим: каждый «25-й кадр» (и страшный, и тёплый) заменяется скримером Фокси со звуком.")
            .define("foxy_jumpscare", false);
        BLIND_HIDES_DISTANT_HORIZONS = b.comment("Слепой: пока черта действует, отключать отрисовку Distant Horizons (иначе дальние участки видны сквозь туман).")
            .define("blind_hides_distant_horizons", true);
        SPEC = b.build();
    }

    private ClientConfig() {
    }

    public static boolean blindHidesDh() {
        try {
            return BLIND_HIDES_DISTANT_HORIZONS.get();
        } catch (Throwable t) {
            return true;
        }
    }

    public static boolean foxy() {
        try {
            return FOXY_JUMPSCARE.get();
        } catch (Throwable t) {
            return false;
        }
    }
}
