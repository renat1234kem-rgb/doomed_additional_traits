package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Рисует нашу категорию на экране выбора черт Doomed (TraitSelectScreen).
 * Без миксинов: слушаем ScreenEvent.Render.Post и рисуем поверх экрана.
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TraitScreenCategory {
    private static final String TRAIT_SCREEN = "net.mattlives.doomedmatu.client.screen.TraitSelectScreen";
    private static final String TRAIT_ENUM = "net.mattlives.doomedmatu.body.Trait";

    // Константы раскладки TraitSelectScreen (скопированы из Doomed 0.4.7.3)
    private static final int ROW_H = 13;
    private static final int LIST_TOP = 84;
    private static final int DETAIL_H = 58;
    private static final int COL_W = 176;
    private static final int GUTTER = 14;

    private static final int TITLE_COLOR = 0xFF8FC8FF;
    private static final int HINT_COLOR = 0xFF6B7F94;
    private static final int LINE_COLOR = 0x558FC8FF;

    private static boolean counted;
    private static int perkCount = -1;
    private static int flawCount = -1;

    private TraitScreenCategory() {
    }

    @SubscribeEvent
    public static void onRenderPost(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!TRAIT_SCREEN.equals(screen.getClass().getName())) {
            return;
        }
        countTraits(screen);

        int width = screen.width;
        int height = screen.height;

        int leftX = width / 2 - COL_W - GUTTER / 2;
        int detailTop = Math.max(131, height - DETAIL_H - 32);
        int visibleRows = Math.max(3, (detailTop - LIST_TOP - 8) / ROW_H);

        // Сколько строк реально занимают основные колонки
        int rows = visibleRows;
        if (perkCount >= 0 && flawCount >= 0) {
            rows = Math.min(visibleRows, Math.max(perkCount, flawCount));
        }

        int y = LIST_TOP + rows * ROW_H + 12;
        // Не рисуем, если не помещается над панелью описания
        if (y + 24 > detailTop - 4) {
            return;
        }

        GuiGraphics gg = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;

        gg.drawString(font, Component.translatable("doomed_traits_additions.category.title"), leftX, y, TITLE_COLOR, false);
        gg.fill(leftX, y + 11, leftX + COL_W * 2 + GUTTER, y + 12, LINE_COLOR);
        gg.drawString(font, Component.translatable("doomed_traits_additions.category.empty"), leftX, y + 16, HINT_COLOR, false);
    }

    /** Считаем перки и недостатки в enum Trait Doomed через рефлексию (один раз). */
    private static void countTraits(Screen screen) {
        if (counted) {
            return;
        }
        counted = true;
        try {
            Class<?> traitClass = Class.forName(TRAIT_ENUM, false, screen.getClass().getClassLoader());
            Method isPerk = traitClass.getMethod("isPerk");
            int perks = 0;
            int flaws = 0;
            for (Object t : traitClass.getEnumConstants()) {
                if ((Boolean) isPerk.invoke(t)) {
                    perks++;
                } else {
                    flaws++;
                }
            }
            perkCount = perks;
            flawCount = flaws;
        } catch (Throwable e) {
            DoomedTraitsAdditions.LOGGER.warn("Could not read Doomed Trait enum, using fallback layout", e);
        }
    }
}
