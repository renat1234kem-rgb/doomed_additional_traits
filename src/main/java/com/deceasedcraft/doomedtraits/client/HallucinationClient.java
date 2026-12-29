package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.config.ClientConfig;
import com.deceasedcraft.doomedtraits.net.QteType;
import com.deceasedcraft.doomedtraits.net.S2CFxPacket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Клиентская часть галлюцинаций Хардкорной шизофрении. */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class HallucinationClient {
    private record Img(ResourceLocation loc, int w, int h) {
    }

    private static Img img(String name, int w, int h) {
        return new Img(Fx.tex(name), w, h);
    }

    private static final List<Img> BAD = List.of(
        img("bad_1", 256, 256), img("bad_2", 256, 256), img("bad_3", 256, 256),
        img("bad_4", 256, 256), img("bad_5", 256, 256), img("bad_6", 256, 256));
    private static final List<Img> WARM = List.of(img("warm_1", 256, 256), img("warm_2", 256, 256), img("warm_3", 256, 256));
    private static final Img FOXY = img("foxy", 638, 480);
    private static final SoundEvent FOXY_SCREAM =
        SoundEvent.createVariableRangeEvent(new ResourceLocation(DoomedTraitsAdditions.MOD_ID, "foxy_scream"));

    private static final RandomSource RNG = RandomSource.create();
    /** Показатели панели, которые можно подделать: имена методов ClientDoomedData. */
    private static final String[] VITAL_KEYS = {"getHeartRate", "getSystolicBP", "getDiastolicBP", "getSpO2",
        "getRespiration", "getBodyTemp", "getBloodVolume", "getMood", "getRedCellFraction", "getPain"};
    private static final int BLOODLUST_RAMP_TICKS = 4800;

    private record Playing(SoundInstance inst, long stopAt) {
    }

    private static final List<Playing> PLAYING = new ArrayList<>();
    private static final Map<String, Float> FAKE = new HashMap<>();
    private static final PostFx GLOOM = new PostFx("gloom");

    // таймеры эффектов по номеру типа S2CFxPacket: когда кончится и сколько длится всего
    private static final long[] UNTIL = new long[32];
    private static final long[] TOTAL = new long[32];

    private static long now;
    private static Img currentImage = BAD.get(0);
    private static int imageJitterX;
    private static int imageJitterY;
    private static long nextVitalReroll;
    private static long nextBloodBeat;
    private static int shadowSide;
    private static float shadowYaw;
    private static int resist;

    private HallucinationClient() {
    }

    private static void start(int type, int duration) {
        TOTAL[type] = Math.max(1, duration);
        UNTIL[type] = now + TOTAL[type];
    }

    private static boolean on(int type) {
        return now < UNTIL[type];
    }

    /** Плавное появление за fadeIn тиков и исчезание за fadeOut тиков: 0..1. */
    private static float envelope(int type, float partial, float fadeIn, float fadeOut) {
        if (!on(type)) {
            return 0.0F;
        }
        float left = UNTIL[type] - now - partial;
        return Mth.clamp(Math.min((TOTAL[type] - left) / fadeIn, left / fadeOut), 0.0F, 1.0F);
    }

    private static float bloodRamp() {
        return Math.min(1.0F, (now - (UNTIL[S2CFxPacket.BLOODLUST] - TOTAL[S2CFxPacket.BLOODLUST])) / (float) BLOODLUST_RAMP_TICKS);
    }

    public static void handle(int type, int duration, int arg, String str) {
        Minecraft mc = Minecraft.getInstance();
        switch (type) {
            case S2CFxPacket.IMAGE -> showImage(mc, duration, arg);
            case S2CFxPacket.HEAD_SNAP -> {
                LocalPlayer p = mc.player;
                if (p != null) {
                    p.setYRot(p.getYRot() + arg);
                    p.yRotO = p.getYRot();
                }
            }
            case S2CFxPacket.FAKE_VITALS -> startFakeVitals(duration);
            case S2CFxPacket.QTE -> {
                closeScreens(mc);
                if (mc.player != null && arg >= 0 && arg < QteType.values().length) {
                    mc.setScreen(new QteScreen(QteType.values()[arg]));
                }
            }
            case S2CFxPacket.SOUND -> playLocal(mc, str, arg / 100.0F, duration);
            case S2CFxPacket.BLOODLUST -> {
                if (arg == 0) {
                    UNTIL[type] = 0;
                } else {
                    start(type, duration);
                    nextBloodBeat = now;
                }
            }
            case S2CFxPacket.SHADOW -> {
                start(type, duration);
                shadowSide = arg;
                shadowYaw = mc.player == null ? 0.0F : mc.player.getYRot();
            }
            case S2CFxPacket.PANIC_RUN -> {
                closeScreens(mc);
                start(type, duration);
                resist = 0;
            }
            case S2CFxPacket.INVERT, S2CFxPacket.RED_FLASH, S2CFxPacket.VIGNETTE, S2CFxPacket.SHAKE,
                 S2CFxPacket.BLACKOUT, S2CFxPacket.DEPRESSION -> start(type, duration);
            case S2CFxPacket.CLEAR_ALL -> {
                clear(mc);
                ExtraHallucinations.clear();
            }
            default -> ExtraHallucinations.handle(type, duration, arg);
        }
    }

    /** Остановить все эффекты немедленно. */
    private static void clear(Minecraft mc) {
        Arrays.fill(UNTIL, 0L);
        FAKE.clear();
        for (Playing p : PLAYING) {
            mc.getSoundManager().stop(p.inst());
        }
        PLAYING.clear();
        GLOOM.close();
        if (mc.screen instanceof QteScreen) {
            mc.setScreen(null);
        }
    }

    // ---------- картинки 25-го кадра ----------

    private static void showImage(Minecraft mc, int duration, int category) {
        imageJitterX = RNG.nextInt(17) - 8;
        imageJitterY = RNG.nextInt(17) - 8;
        if (ClientConfig.foxy()) {
            currentImage = FOXY;
            start(S2CFxPacket.IMAGE, Math.max(duration, 10));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(FOXY_SCREAM, 1.0F, 1.0F));
            return;
        }
        List<Img> pool = category == 1 ? WARM : BAD;
        currentImage = pool.get(RNG.nextInt(pool.size()));
        start(S2CFxPacket.IMAGE, duration);
    }

    // ---------- звук «в голове» ----------

    private static void playLocal(Minecraft mc, String id, float volume, int stopTicks) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) {
            return;
        }
        SoundEvent ev = ForgeRegistries.SOUND_EVENTS.getValue(rl);
        if (ev == null) {
            ev = SoundEvent.createVariableRangeEvent(rl);
        }
        SoundInstance inst = SimpleSoundInstance.forUI(ev, 1.0F, volume);
        mc.getSoundManager().play(inst);
        if (stopTicks > 0) {
            PLAYING.add(new Playing(inst, now + stopTicks));
        }
    }

    // ---------- лже-показатели ----------

    private static void startFakeVitals(int duration) {
        start(S2CFxPacket.FAKE_VITALS, duration);
        nextVitalReroll = now + 100;
        FAKE.clear();
        // примерно половина показателей «критические», минимум два
        int forced = RNG.nextInt(VITAL_KEYS.length);
        int second = (forced + 1 + RNG.nextInt(VITAL_KEYS.length - 1)) % VITAL_KEYS.length;
        for (int i = 0; i < VITAL_KEYS.length; i++) {
            FAKE.put(VITAL_KEYS[i], gen(VITAL_KEYS[i], i == forced || i == second || RNG.nextFloat() < 0.4F));
        }
    }

    private static float range(float lo, float hi) {
        return lo + RNG.nextFloat() * (hi - lo);
    }

    /** Случайное лживое значение показателя: опасное (критическое) или просто «не то». */
    private static float gen(String key, boolean danger) {
        boolean low = RNG.nextBoolean();
        return switch (key) {
            case "getHeartRate" -> danger ? (low ? range(25, 40) : range(170, 230)) : range(55, 115);
            case "getSystolicBP" -> danger ? (low ? range(50, 75) : range(200, 270)) : range(95, 155);
            case "getDiastolicBP" -> danger ? (low ? range(25, 45) : range(120, 160)) : range(55, 100);
            case "getSpO2" -> danger ? range(50, 82) : range(90, 100);
            case "getRespiration" -> danger ? (low ? range(3, 7) : range(32, 48)) : range(10, 24);
            case "getBodyTemp" -> danger ? (low ? range(26, 31) : range(41.5F, 44.5F)) : range(35.8F, 38.4F);
            case "getBloodVolume" -> danger ? range(0.7F, 1.8F) : range(3.8F, 5.6F);
            case "getMood" -> danger ? -100.0F : range(-40, 45);
            case "getRedCellFraction" -> danger ? range(0.2F, 0.5F) : range(0.8F, 1.15F);
            default -> danger ? range(85, 100) : range(0, 35); // боль
        };
    }

    /** Подмена показателя панели здоровья, пока идёт галлюцинация. */
    public static float fake(String key, float real) {
        if (!on(S2CFxPacket.FAKE_VITALS)) {
            return real;
        }
        Float f = FAKE.get(key);
        return f == null ? real : f;
    }

    // ---------- закрытие интерфейсов ----------

    private static void closeScreens(Minecraft mc) {
        if (mc.screen != null && mc.player != null) {
            mc.player.closeContainer();
            if (mc.screen != null) {
                mc.setScreen(null);
            }
        }
    }

    // ---------- события ----------

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        now++;
        Minecraft mc = Minecraft.getInstance();

        for (Iterator<Playing> it = PLAYING.iterator(); it.hasNext(); ) {
            Playing p = it.next();
            if (now >= p.stopAt()) {
                mc.getSoundManager().stop(p.inst());
                it.remove();
            }
        }

        if (on(S2CFxPacket.FAKE_VITALS) && now >= nextVitalReroll) {
            nextVitalReroll = now + 120 + RNG.nextInt(120);
            String key = VITAL_KEYS[RNG.nextInt(VITAL_KEYS.length)];
            FAKE.put(key, gen(key, RNG.nextFloat() < 0.5F));
        }

        if (on(S2CFxPacket.BLOODLUST) && now >= nextBloodBeat) {
            float ramp = bloodRamp();
            nextBloodBeat = now + Math.round(34 - 14 * ramp);
            mc.getSoundManager().play(SimpleSoundInstance.forUI(
                SoundEvent.createVariableRangeEvent(new ResourceLocation("doomedmatu", "heartthump_heavy")),
                0.9F + 0.3F * ramp, 0.5F + 0.5F * ramp));
        }

        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        if (on(S2CFxPacket.SHADOW) && Math.abs(Mth.wrapDegrees(player.getYRot() - shadowYaw)) >= 120.0F) {
            UNTIL[S2CFxPacket.SHADOW] = 0;
        }
        if (on(S2CFxPacket.PANIC_RUN)) {
            // удерживая Shift около секунды, можно взять ноги под контроль
            resist = mc.options.keyShift.isDown() ? resist + 1 : Math.max(0, resist - 2);
            if (resist >= 25) {
                UNTIL[S2CFxPacket.PANIC_RUN] = 0;
            } else if (resist == 0) {
                player.setSprinting(true);
            }
        }
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        var in = event.getInput();
        if (on(S2CFxPacket.PANIC_RUN)) {
            in.forwardImpulse = in.shiftKeyDown ? 0.3F : 1.0F;
            in.up = true;
            in.down = false;
        }
        if (!on(S2CFxPacket.INVERT)) {
            return;
        }
        in.forwardImpulse = -in.forwardImpulse;
        in.leftImpulse = -in.leftImpulse;
        boolean up = in.up;
        in.up = in.down;
        in.down = up;
        boolean left = in.left;
        in.left = in.right;
        in.right = left;
    }

    /** Плавная тряска из наложенных синусоид (без дёрганого случайного шума). */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        float partial = (float) event.getPartialTick();
        float amp = 2.2F * envelope(S2CFxPacket.SHAKE, partial, 2.0F, 20.0F);
        if (on(S2CFxPacket.BLOODLUST)) {
            amp = Math.max(amp, 0.4F * bloodRamp());
        }
        if (amp <= 0.0F) {
            return;
        }
        float t = now + partial;
        event.setYaw(event.getYaw() + Mth.sin(t * 2.1F) * Mth.cos(t * 0.7F) * amp * 0.6F);
        event.setPitch(event.getPitch() + Mth.sin(t * 2.7F + 1.3F) * amp * 0.4F);
        event.setRoll(event.getRoll() + Mth.sin(t * 1.3F) * amp * 0.9F);
    }

    @SubscribeEvent
    public static void onRenderGuiPre(RenderGuiEvent.Pre event) {
        if (on(S2CFxPacket.DEPRESSION)) {
            GLOOM.process(event.getPartialTick()); // мир выцветает
        } else {
            GLOOM.close();
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics gg = event.getGuiGraphics();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        float partial = event.getPartialTick();
        float t = now + partial;

        float k = envelope(S2CFxPacket.SHADOW, partial, 60.0F, 1.0F);
        if (k > 0.0F) {
            // тень выползает сбоку, с той стороны, откуда надо оборачиваться
            int sh = (int) (h * (0.75F + 0.35F * k));
            int sw = sh / 2;
            int x = shadowSide < 0 ? (int) (-sw * (0.55F - 0.35F * k)) : w - (int) (sw * (0.45F + 0.35F * k));
            Fx.vignette(gg, w, h, 0x000000, 0.8F * k);
            Fx.draw(gg, Fx.SHADOW, x, h - sh + 10 + (int) (Mth.sin(t * 0.2F) * 3), sw, sh, 64, 128, 0xFFFFFF, 0.35F + 0.65F * k);
        }

        float red = on(S2CFxPacket.RED_FLASH) ? envelope(S2CFxPacket.RED_FLASH, partial, 1.0F, TOTAL[S2CFxPacket.RED_FLASH]) : 0.0F;
        if (red > 0.0F) {
            gg.fill(0, 0, w, h, Fx.argb(0.3F * red, 0xB00000));
            Fx.vignette(gg, w, h, 0x900000, red);
        }

        k = envelope(S2CFxPacket.VIGNETTE, partial, TOTAL[S2CFxPacket.VIGNETTE] / 2.0F, TOTAL[S2CFxPacket.VIGNETTE] / 3.0F);
        if (k > 0.0F) {
            Fx.tunnel(gg, w, h, k * (0.85F + 0.05F * Mth.sin(t * 0.25F)));
        }

        k = envelope(S2CFxPacket.DEPRESSION, partial, 25.0F, 50.0F);
        if (k > 0.0F) {
            gg.fill(0, 0, w, h, Fx.argb(0.22F * k, 0x081028));
            Fx.vignette(gg, w, h, 0x050A20, k);
            for (int i = 0; i < 40; i++) { // медленный «дождь» перед глазами
                int x = (i * 97 + 13) % w;
                int y = (int) ((t * (1.5F + i % 3) + i * 53) % (h + 30)) - 30;
                gg.fill(x, y, x + 1, y + 10 + i % 12, Fx.argb(0.25F * k, 0x9FB0D0));
            }
        }

        if (on(S2CFxPacket.BLOODLUST)) {
            float ramp = bloodRamp();
            // двойной удар сердца
            float beat = Math.max(0.0F, Mth.sin(t * (0.22F + 0.14F * ramp)));
            float pulse = 0.45F + 0.55F * beat * beat * beat * beat;
            Fx.vignette(gg, w, h, 0x8A0000, (0.35F + 0.65F * ramp) * pulse);
            Fx.draw(gg, Fx.VEINS, 0, 0, w, h, 256, 256, 0x7A0000, ramp * (0.5F + 0.5F * pulse));
        }

        k = envelope(S2CFxPacket.BLACKOUT, partial, TOTAL[S2CFxPacket.BLACKOUT] * 0.25F, TOTAL[S2CFxPacket.BLACKOUT] * 0.35F);
        if (k > 0.0F) {
            Fx.eyelids(gg, w, h, k);
        }

        if (on(S2CFxPacket.IMAGE)) {
            gg.blit(currentImage.loc(), imageJitterX - 10, imageJitterY - 10, w + 20, h + 20, 0.0F, 0.0F,
                currentImage.w(), currentImage.h(), currentImage.w(), currentImage.h());
        }

        if (on(S2CFxPacket.PANIC_RUN)) {
            Fx.vignette(gg, w, h, 0x000000, 0.6F + 0.2F * Mth.sin(t * 0.6F));
            gg.drawCenteredString(mc.font, Component.translatable("doomed_traits_additions.fx.run"), w / 2, h / 2 + 24, 0xFFFF6060);
            gg.fill(w / 2 - 40, h / 2 + 36, w / 2 + 40, h / 2 + 39, 0x80000000);
            gg.fill(w / 2 - 40, h / 2 + 36, w / 2 - 40 + resist * 80 / 25, h / 2 + 39, 0xFFE0E0E0);
        }
    }
}
