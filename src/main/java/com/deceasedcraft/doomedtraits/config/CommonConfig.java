package com.deceasedcraft.doomedtraits.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Общие настройки (файл config/doomed_traits_additions-common.toml, читается на сервере). */
public final class CommonConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue FRIEND_VOICE;
    public static final ForgeConfigSpec.BooleanValue DOCTOR_SKIPS_CONSENT;
    public static final ForgeConfigSpec.BooleanValue DTA_REQUIRES_OP;
    public static final ForgeConfigSpec.BooleanValue LACTOSE_CHECKS_RECIPES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        FRIEND_VOICE = b.comment("Озвучка реплик воображаемого друга Doomed (голосовые звуки). false = только текст.")
            .define("friend_voice", false);
        DOCTOR_SKIPS_CONSENT = b.comment("Доктор лечит пациента из его панели без запроса согласия (уколы, ампутации и т. п.), даже если Doomed требует согласия для обычных игроков.")
            .define("doctor_skips_consent", true);
        DTA_REQUIRES_OP = b.comment("Отладочные команды /dta: true = нужны права оператора (и творческий режим), false = достаточно творческого режима.")
            .define("dta_requires_op", true);
        LACTOSE_CHECKS_RECIPES = b.comment("Непереносимость лактозы: считать молочными и блюда, в рецепте которых (в том числе через промежуточные предметы) есть молочное: блины, выпечка и т. п.")
            .define("lactose_checks_recipes", true);
        SPEC = b.build();
    }

    private CommonConfig() {
    }

    public static boolean friendVoice() {
        return get(FRIEND_VOICE, false);
    }

    public static boolean doctorSkipsConsent() {
        return get(DOCTOR_SKIPS_CONSENT, true);
    }

    public static boolean dtaRequiresOp() {
        return get(DTA_REQUIRES_OP, true);
    }

    public static boolean lactoseChecksRecipes() {
        return get(LACTOSE_CHECKS_RECIPES, true);
    }

    private static boolean get(ForgeConfigSpec.BooleanValue v, boolean fallback) {
        try {
            return v.get();
        } catch (Throwable t) { // конфиг ещё не загружен
            return fallback;
        }
    }
}
