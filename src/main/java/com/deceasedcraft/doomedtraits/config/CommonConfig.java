package com.deceasedcraft.doomedtraits.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Общие настройки (файл config/doomed_traits_additions-common.toml, читается на сервере). */
public final class CommonConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue FRIEND_VOICE;
    public static final ForgeConfigSpec.BooleanValue DOCTOR_SKIPS_CONSENT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        FRIEND_VOICE = b.comment("Озвучка реплик воображаемого друга Doomed (голосовые звуки). false = только текст.")
            .define("friend_voice", false);
        DOCTOR_SKIPS_CONSENT = b.comment("Доктор лечит пациента из его панели без запроса согласия (уколы, ампутации и т. п.), даже если Doomed требует согласия для обычных игроков.")
            .define("doctor_skips_consent", true);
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

    private static boolean get(ForgeConfigSpec.BooleanValue v, boolean fallback) {
        try {
            return v.get();
        } catch (Throwable t) { // конфиг ещё не загружен
            return fallback;
        }
    }
}
