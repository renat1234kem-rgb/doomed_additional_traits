package com.deceasedcraft.doomedtraits.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Клиентские настройки (файл config/doomed_traits_additions-client.toml). */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue FOXY_JUMPSCARE;
    public static final ForgeConfigSpec.BooleanValue BLIND_HIDES_DISTANT_HORIZONS;
    public static final ForgeConfigSpec.BooleanValue BLIND_DISABLES_SHADERS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        FOXY_JUMPSCARE = b.comment("Шуточный режим: каждый «25-й кадр» (и страшный, и тёплый) заменяется скримером Фокси со звуком.")
            .define("foxy_jumpscare", false);
        BLIND_HIDES_DISTANT_HORIZONS = b.comment("Слепой: пока черта действует, отключать отрисовку Distant Horizons (иначе дальние участки видны сквозь туман).")
            .define("blind_hides_distant_horizons", true);
        BLIND_DISABLES_SHADERS = b.comment("Слепой: пока черта действует, выключать шейдеры Oculus/Iris (они подменяют туман; при их включении дальность видимости не ограничивается). Возвращаются при снятии черты или выходе из мира.")
            .define("blind_disables_shaders", true);
        SPEC = b.build();
    }

    private ClientConfig() {
    }

    public static boolean blindDisablesShaders() {
        try {
            return BLIND_DISABLES_SHADERS.get();
        } catch (Throwable t) {
            return true;
        }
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
