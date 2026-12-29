package com.deceasedcraft.doomedtraits.config;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Общие настройки (файл config/doomed_traits_additions-common.toml, читается на сервере). */
public final class CommonConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue FRIEND_VOICE;
    public static final ForgeConfigSpec.BooleanValue DOCTOR_SKIPS_CONSENT;
    public static final ForgeConfigSpec.BooleanValue DTA_REQUIRES_OP;
    public static final ForgeConfigSpec.BooleanValue LACTOSE_CHECKS_RECIPES;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> LACTOSE_SAFE_ITEMS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> LACTOSE_DAIRY_ITEMS;
    public static final ForgeConfigSpec.DoubleValue SCHIZO_MIN_MINUTES;
    public static final ForgeConfigSpec.DoubleValue SCHIZO_MAX_MINUTES;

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
        LACTOSE_SAFE_ITEMS = b.comment("Непереносимость лактозы: предметы, от которых точно не тошнит (id, например doomedmatu:sleepingpills).")
            .defineList("lactose_safe_items", List.of("doomedmatu:sleepingpills"), o -> o instanceof String);
        LACTOSE_DAIRY_ITEMS = b.comment("Непереносимость лактозы: дополнительные молочные предметы (id), которых мод не распознал сам.")
            .defineList("lactose_dairy_items", List.of(), o -> o instanceof String);
        SCHIZO_MIN_MINUTES = b.comment("Хардкорная шизофрения: минимальный и максимальный промежуток между галлюцинациями здорового игрока, минут. При повреждении мозга оба уменьшаются (до 55%).")
            .defineInRange("schizo_min_minutes", 1.5, 0.2, 60.0);
        SCHIZO_MAX_MINUTES = b.defineInRange("schizo_max_minutes", 8.0, 0.5, 120.0);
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

    public static boolean lactoseSafe(String id) {
        return SPEC.isLoaded() && LACTOSE_SAFE_ITEMS.get().contains(id);
    }

    public static boolean lactoseDairy(String id) {
        return SPEC.isLoaded() && LACTOSE_DAIRY_ITEMS.get().contains(id);
    }

    public static double schizoMinMinutes() {
        return SPEC.isLoaded() ? SCHIZO_MIN_MINUTES.get() : 1.5;
    }

    public static double schizoMaxMinutes() {
        return SPEC.isLoaded() ? SCHIZO_MAX_MINUTES.get() : 8.0;
    }

    private static boolean get(ForgeConfigSpec.BooleanValue v, boolean fallback) {
        try {
            return v.get();
        } catch (Throwable t) { // конфиг ещё не загружен
            return fallback;
        }
    }
}
