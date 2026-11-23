package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Надпись «ПАЦИЕНТ: ник» поверх чужой панели здоровья (скан Doomed), чтобы не спутать её со своей. */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PatientBanner {
    private static final String SCAN_SCREEN = "net.mattlives.doomedmatu.client.screen.WitnessPatientScanScreen";
    private static boolean failed;

    private PatientBanner() {
    }

    private static String patientName(Screen screen) {
        try {
            Field f = screen.getClass().getDeclaredField("scan");
            f.setAccessible(true);
            Object scan = f.get(screen);
            Method m = scan.getClass().getDeclaredMethod("patientName");
            m.setAccessible(true);
            return String.valueOf(m.invoke(scan));
        } catch (Throwable t) {
            if (!failed) {
                failed = true;
                DoomedTraitsAdditions.LOGGER.warn("PatientBanner: не удалось прочитать имя пациента", t);
            }
            return null;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRender(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!SCAN_SCREEN.equals(screen.getClass().getName())) {
            return;
        }
        String name = patientName(screen);
        if (name == null) {
            return;
        }
        GuiGraphics gg = event.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        gg.pose().pushPose();
        gg.pose().translate(0.0F, 0.0F, 400.0F);
        gg.fill(0, 0, screen.width, 14, 0xD0123A28);
        gg.fill(0, 14, screen.width, 15, 0xFF4FD08A);
        gg.drawCenteredString(mc.font, Component.translatable("doomed_traits_additions.patient", name), screen.width / 2, 3, 0xFF9FFFC0);
        gg.pose().popPose();
    }
}
