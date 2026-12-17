package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.net.C2SActionPacket;
import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CCoopPacket;
import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.client.ClientDoomedData;
import net.mattlives.doomedmatu.client.screen.StatusPanelScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Совместное лечение на панели здоровья: курсор второго игрока, значки «эту часть тела уже лечат»
 * и кнопки доктора («Снаряжение», «СЛР»). Всё рисуется в координатах холста панели Doomed (480x270 или 720x400),
 * поэтому у обоих игроков курсоры совпадают независимо от размера окна.
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientCoop {
    private record Remote(String name, float x, float y, long ms) {
    }

    private static final Map<UUID, Remote> REMOTE = new LinkedHashMap<>();
    private static final Map<BodyPart, String> BUSY = new EnumMap<>(BodyPart.class);
    private static final int BTN_H = 12;
    private static final int EQUIP_W = 84;
    private static final int CPR_W = 44;
    private static final int FEED_W = 84;
    private static final int GAP = 6;

    private static float handX;
    private static float handY;
    private static float sentX = Float.NaN;
    private static float sentY;
    private static boolean panelOpen;
    private static int ticks;
    private static int lastSend;
    private static int panelW = 480;
    private static int panelH = 270;
    private static Method regionOf;
    private static boolean regionFailed;

    private ClientCoop() {
    }

    private static void send(C2SActionPacket p) {
        ModNet.CHANNEL.sendToServer(p);
    }

    public static void reset() {
        REMOTE.clear();
        BUSY.clear();
        panelOpen = false;
        sentX = Float.NaN;
    }

    // ---------- приём от сервера ----------

    public static void handle(S2CCoopPacket p) {
        switch (p.kind) {
            case CURSOR -> REMOTE.put(p.id, new Remote(p.name, p.x, p.y, System.currentTimeMillis()));
            case GONE -> REMOTE.remove(p.id);
            case BUSY -> {
                BUSY.clear();
                BUSY.putAll(p.busy);
            }
            case PATIENT_BEGIN -> PatientSwap.beginIncoming(p.entityId);
            case PATIENT_END -> PatientSwap.endIncoming();
        }
    }

    // ---------- отправка: открыта ли панель и где курсор ----------

    public static void trackHand(float x, float y) {
        handX = x;
        handY = y;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean open = mc.player != null && mc.screen instanceof StatusPanelScreen;
        ticks++;
        if (open != panelOpen) {
            panelOpen = open;
            send(new C2SActionPacket(open ? C2SActionPacket.Action.PANEL_OPEN : C2SActionPacket.Action.PANEL_CLOSE));
            if (!open) {
                REMOTE.clear();
                BUSY.clear();
                sentX = Float.NaN;
            }
        }
        if (open && ticks % 2 == 0) {
            boolean moved = Float.isNaN(sentX) || Math.abs(handX - sentX) > 0.5F || Math.abs(handY - sentY) > 0.5F;
            if (moved || ticks - lastSend >= 20) {
                send(new C2SActionPacket(C2SActionPacket.Action.CURSOR, handX, handY));
                sentX = handX;
                sentY = handY;
                lastSend = ticks;
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    // ---------- отрисовка поверх панели ----------

    private static Rect2i partRect(Object panel, BodyPart part) {
        if (regionFailed) {
            return null;
        }
        try {
            if (regionOf == null) {
                regionOf = StatusPanelScreen.class.getDeclaredMethod("regionOf", BodyPart.class);
                regionOf.setAccessible(true);
            }
            return (Rect2i) regionOf.invoke(panel, part);
        } catch (ReflectiveOperationException | RuntimeException e) {
            regionFailed = true;
            DoomedTraitsAdditions.LOGGER.warn("ClientCoop: не удалось получить области тела панели, значки занятости отключены", e);
            return null;
        }
    }

    private static void box(GuiGraphics gg, int x1, int y1, int x2, int y2, int fill, int border) {
        gg.fill(x1, y1, x2, y2, fill);
        gg.fill(x1, y1, x2, y1 + 1, border);
        gg.fill(x1, y2 - 1, x2, y2, border);
        gg.fill(x1, y1, x1 + 1, y2, border);
        gg.fill(x2 - 1, y1, x2, y2, border);
    }

    private static int[] equipRect() {
        int x = (panelW - (EQUIP_W + GAP + CPR_W + GAP + FEED_W)) / 2;
        return new int[] {x, panelH - 14, EQUIP_W, BTN_H};
    }

    private static int[] cprRect() {
        int[] e = equipRect();
        return new int[] {e[0] + EQUIP_W + GAP, e[1], CPR_W, BTN_H};
    }

    private static int[] feedRect() {
        int[] c = cprRect();
        return new int[] {c[0] + CPR_W + GAP, c[1], FEED_W, BTN_H};
    }

    private static boolean inside(int[] r, double x, double y) {
        return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
    }

    private static void button(GuiGraphics gg, Font font, int[] r, Component label, boolean enabled, boolean hover) {
        int fill = !enabled ? 0xC0303030 : hover ? 0xE02F6B4A : 0xC0204030;
        int text = enabled ? 0xFFE8FFF0 : 0xFF8A8A8A;
        box(gg, r[0], r[1], r[0] + r[2], r[1] + r[3], fill, enabled ? 0xFF4FD08A : 0xFF555555);
        gg.drawCenteredString(font, label, r[0] + r[2] / 2, r[1] + 2, text);
    }

    /** Вызывается из renderAboveHand панели (внутри холста, данные пациента подставлены, если смотрит доктор). */
    public static void drawOverlay(Object panel, GuiGraphics gg, float mx, float my) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        Screen screen = (Screen) panel;
        panelW = screen.width;
        panelH = screen.height;

        for (Map.Entry<BodyPart, String> e : BUSY.entrySet()) {
            Rect2i r = partRect(panel, e.getKey());
            if (r == null) {
                continue;
            }
            int cx = r.getX() + r.getWidth() / 2;
            int x = cx - 5;
            int y = r.getY() + 2;
            box(gg, x, y, x + 11, y + 11, 0xE0123A28, 0xFF4FD08A);
            gg.fill(x + 4, y + 2, x + 7, y + 9, 0xFFFFFFFF);
            gg.fill(x + 2, y + 4, x + 9, y + 7, 0xFFFFFFFF);
            String who = e.getValue();
            gg.drawString(font, who, cx - font.width(who) / 2, y + 13, 0xFF9FFFC0, true);
        }

        long now = System.currentTimeMillis();
        REMOTE.values().removeIf(r -> now - r.ms() > 3000L);
        for (Remote r : REMOTE.values()) {
            int x = Math.round(r.x());
            int y = Math.round(r.y());
            int c = 0xFF55DDFF;
            gg.fill(x - 6, y, x - 2, y + 1, c);
            gg.fill(x + 3, y, x + 7, y + 1, c);
            gg.fill(x, y - 6, x + 1, y - 2, c);
            gg.fill(x, y + 3, x + 1, y + 7, c);
            gg.fill(x - 1, y - 1, x + 2, y + 2, 0xFFFFFFFF);
            gg.drawString(font, r.name(), x + 8, y + 3, c, true);
        }

        if (ClientDoctor.isViewing()) {
            boolean cprReady = ClientDoomedData.isInCardiacArrest();
            button(gg, font, equipRect(), Component.translatable("doomed_traits_additions.doctor.equipment"), true, inside(equipRect(), mx, my));
            button(gg, font, cprRect(), Component.translatable("doomed_traits_additions.doctor.cpr"), cprReady, cprReady && inside(cprRect(), mx, my));
            button(gg, font, feedRect(), Component.translatable("doomed_traits_additions.doctor.feed"), true, inside(feedRect(), mx, my));
        }
    }

    /** Часть тела, на которую пользователь собирался давить (поле part у DirectPressureScreen). */
    public static BodyPart pressurePart(Object pressureScreen) {
        try {
            java.lang.reflect.Field f = pressureScreen.getClass().getDeclaredField("part");
            f.setAccessible(true);
            return (BodyPart) f.get(pressureScreen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Клик по кнопкам доктора (координаты холста панели). Возвращает true, если клик обработан. */
    public static boolean click(double x, double y, int button) {
        if (button != 0 || !ClientDoctor.isViewing()) {
            return false;
        }
        C2SActionPacket.Action action;
        if (inside(equipRect(), x, y)) {
            action = C2SActionPacket.Action.EQUIPMENT;
        } else if (inside(cprRect(), x, y)) {
            action = C2SActionPacket.Action.CPR;
        } else if (inside(feedRect(), x, y)) {
            action = C2SActionPacket.Action.FEED;
        } else {
            return false;
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        send(new C2SActionPacket(action));
        return true;
    }
}
