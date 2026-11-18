package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.net.C2SGunResultPacket;
import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CFxPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Клиентская часть галлюцинаций Хардкорной шизофрении. */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class HallucinationClient {
    private static final ResourceLocation IMAGE = new ResourceLocation(DoomedTraitsAdditions.MOD_ID, "textures/gui/hallucination.png");
    private static final RandomSource RNG = RandomSource.create();

    private static long now;
    private static long invertUntil;
    private static long imageUntil;
    private static long redUntil;
    private static long redTotal = 1;
    private static long vignetteUntil;
    private static long vignetteTotal = 1;
    private static long shakeUntil;
    private static long vitalsUntil;
    private static long blackoutUntil;
    private static long blackoutTotal = 1;
    private static long gunUntil;
    private static long gunTotal = 1;
    private static boolean jumpWasDown;

    private static float heart = 150;
    private static float systolic = 190;
    private static float spo2 = 72;
    private static float resp = 34;

    private HallucinationClient() {
    }

    public static void handle(int type, int duration, int arg) {
        switch (type) {
            case S2CFxPacket.INVERT -> invertUntil = now + duration;
            case S2CFxPacket.IMAGE -> imageUntil = now + Math.max(1, duration);
            case S2CFxPacket.RED_FLASH -> {
                redTotal = Math.max(1, duration);
                redUntil = now + redTotal;
            }
            case S2CFxPacket.VIGNETTE -> {
                vignetteTotal = Math.max(1, duration);
                vignetteUntil = now + vignetteTotal;
            }
            case S2CFxPacket.SHAKE -> shakeUntil = now + duration;
            case S2CFxPacket.HEAD_SNAP -> {
                LocalPlayer p = Minecraft.getInstance().player;
                if (p != null) {
                    p.setYRot(p.getYRot() + arg);
                    p.yRotO = p.getYRot();
                }
            }
            case S2CFxPacket.FAKE_VITALS -> {
                vitalsUntil = now + duration;
                heart = 140 + RNG.nextInt(40);
                systolic = RNG.nextBoolean() ? 60 + RNG.nextInt(20) : 185 + RNG.nextInt(30);
                spo2 = 66 + RNG.nextInt(14);
                resp = 30 + RNG.nextInt(12);
            }
            case S2CFxPacket.GUN -> {
                gunTotal = Math.max(1, duration);
                gunUntil = now + gunTotal;
                jumpWasDown = true;
            }
            case S2CFxPacket.BLACKOUT -> {
                blackoutTotal = Math.max(1, duration);
                blackoutUntil = now + blackoutTotal;
            }
            default -> {
            }
        }
    }

    // ---- лже-показатели ----
    public static boolean vitalsActive() {
        return now < vitalsUntil;
    }

    public static float fakeHeartRate() {
        return heart;
    }

    public static float fakeSystolic() {
        return systolic;
    }

    public static float fakeSpO2() {
        return spo2;
    }

    public static float fakeRespiration() {
        return resp;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        now++;
        Minecraft mc = Minecraft.getInstance();
        if (now < gunUntil && mc.player != null) {
            boolean down = mc.options.keyJump.isDown();
            if (down && !jumpWasDown) {
                gunUntil = 0;
                ModNet.CHANNEL.sendToServer(new C2SGunResultPacket(true));
            }
            jumpWasDown = down;
        }
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (now >= invertUntil) {
            return;
        }
        var in = event.getInput();
        in.forwardImpulse = -in.forwardImpulse;
        in.leftImpulse = -in.leftImpulse;
        boolean up = in.up;
        in.up = in.down;
        in.down = up;
        boolean left = in.left;
        in.left = in.right;
        in.right = left;
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (now >= shakeUntil) {
            return;
        }
        float amp = 2.2F;
        event.setYaw(event.getYaw() + (RNG.nextFloat() - 0.5F) * amp);
        event.setPitch(event.getPitch() + (RNG.nextFloat() - 0.5F) * amp);
        event.setRoll(event.getRoll() + (RNG.nextFloat() - 0.5F) * amp * 1.5F);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics gg = event.getGuiGraphics();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();

        if (now < redUntil) {
            int a = (int) (0x70 * (redUntil - now) / (double) redTotal);
            gg.fill(0, 0, w, h, (a << 24) | 0xFF0000);
        }
        if (now < vignetteUntil) {
            double t = (vignetteUntil - now) / (double) vignetteTotal;
            double k = Math.sin(Math.PI * (1.0 - t));
            int a = (int) (0xC0 * k);
            int bw = (int) (w * 0.30 * k) + 2;
            int bh = (int) (h * 0.30 * k) + 2;
            int c = a << 24;
            gg.fill(0, 0, w, bh, c);
            gg.fill(0, h - bh, w, h, c);
            gg.fill(0, 0, bw, h, c);
            gg.fill(w - bw, 0, w, h, c);
        }
        if (now < blackoutUntil) {
            double t = (blackoutUntil - now) / (double) blackoutTotal;
            int a = (int) (0xFF * Math.min(1.0, Math.sin(Math.PI * (1.0 - t)) * 1.6));
            gg.fill(0, 0, w, h, a << 24);
        }
        if (now < imageUntil) {
            gg.blit(IMAGE, 0, 0, w, h, 0.0F, 0.0F, 256, 256, 256, 256);
        }
        if (now < gunUntil) {
            double left = (gunUntil - now) / (double) gunTotal;
            gg.fill(0, 0, w, h, 0x40000000);
            int pulse = (int) (0x80 + 0x7F * Math.abs(Math.sin(now * 0.4)));
            int color = 0xFF000000 | (pulse << 16) | 0x2020;
            gg.drawCenteredString(mc.font, Component.translatable("doomed_traits_additions.fx.gun"), w / 2, h / 2 - 20, color);
            int barW = (int) (120 * left);
            gg.fill(w / 2 - 60, h / 2 - 6, w / 2 - 60 + barW, h / 2 - 2, 0xFFCC3030);
        }
    }
}
