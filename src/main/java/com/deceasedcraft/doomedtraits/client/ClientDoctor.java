package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.net.C2SActionPacket;
import com.deceasedcraft.doomedtraits.net.ModNet;
import net.mattlives.doomedmatu.client.screen.StatusPanelScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Клиент доктора: открывает обычную панель здоровья Doomed (с данными пациента) и подписывает её.
 * Экран лечения (мини-игра) поверх панели режим не прерывает: после него панель открывается снова,
 * и можно сразу лечить дальше. Режим заканчивается, когда панель закрыта «в игру» (Esc).
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientDoctor {
    private static boolean viewing;
    /** Панель только что закрылась: на ближайшем тике станет ясно, ушли мы в другой экран или в игру. */
    private static boolean panelClosed;
    /** Мы в экране лечения, открытом из панели; после него вернём панель. */
    private static boolean subScreen;
    private static String patientName = "";
    /** Один и тот же экран, чтобы после мини-игры осталась выбранная часть тела. */
    private static StatusPanelScreen panel;

    private ClientDoctor() {
    }

    public static boolean isViewing() {
        return viewing;
    }

    public static void handle(boolean open, String name) {
        Minecraft mc = Minecraft.getInstance();
        panelClosed = false;
        subScreen = false;
        if (open) {
            viewing = true;
            patientName = name;
            panel = new StatusPanelScreen();
            mc.setScreen(panel);
        } else {
            viewing = false;
            PatientSwap.clear();
            if (mc.screen instanceof StatusPanelScreen) {
                mc.setScreen(null);
            }
        }
    }

    @SubscribeEvent
    public static void onClosing(ScreenEvent.Closing event) {
        if (viewing && event.getScreen() instanceof StatusPanelScreen) {
            panelClosed = true;
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            PatientSwap.ensureExited();
            return;
        }
        if (!viewing || mc.player == null) {
            return;
        }
        if (panelClosed) {
            panelClosed = false;
            if (mc.screen == null) {
                viewing = false;
                PatientSwap.clear();
                ModNet.CHANNEL.sendToServer(new C2SActionPacket(C2SActionPacket.Action.DOCTOR_END));
            } else if (!(mc.screen instanceof StatusPanelScreen)) {
                subScreen = true;
            }
        } else if (subScreen && mc.screen == null) {
            subScreen = false;
            mc.setScreen(panel);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        PatientSwap.clear();
        viewing = false;
        panelClosed = false;
        subScreen = false;
        panel = null;
    }

    /** Зелёная рамка и надпись «ПАЦИЕНТ: ник», чтобы не спутать чужую панель со своей. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRender(ScreenEvent.Render.Post event) {
        if (!viewing || !(event.getScreen() instanceof StatusPanelScreen)) {
            return;
        }
        GuiGraphics gg = event.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        gg.pose().pushPose();
        gg.pose().translate(0.0F, 0.0F, 400.0F);
        // У панели Doomed своя «виртуальная» ширина экрана, поэтому рамку считаем по размерам окна
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int c = 0xFF4FD08A;
        gg.fill(0, 0, w, 2, c);
        gg.fill(0, h - 2, w, h, c);
        gg.fill(0, 0, 2, h, c);
        gg.fill(w - 2, 0, w, h, c);
        gg.fill(w / 2 - 120, 2, w / 2 + 120, 16, 0xE0123A28);
        gg.drawCenteredString(mc.font, Component.translatable("doomed_traits_additions.patient", patientName), w / 2, 5, 0xFF9FFFC0);
        gg.pose().popPose();
    }
}
