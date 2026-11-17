package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.mixin.TraitSelectScreenAccessor;
import java.util.List;
import net.mattlives.doomedmatu.body.Trait;
import net.mattlives.doomedmatu.client.ClientSfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Категория «Doomed traits additions» на экране выбора черт Doomed (TraitSelectScreen).
 * Рисуем поверх экрана и перехватываем клики; выбранные черты кладём в тот же mask экрана,
 * а баланс и проверку считает сам Doomed (через миксин на Trait).
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TraitScreenCategory {
    private static final String TRAIT_SCREEN = "net.mattlives.doomedmatu.client.screen.TraitSelectScreen";

    // Раскладка TraitSelectScreen (Doomed 0.4.7.3)
    private static final int ROW_H = 13;
    private static final int LIST_TOP = 84;
    private static final int DETAIL_H = 58;
    private static final int COL_W = 176;
    private static final int GUTTER = 14;
    private static final int HEADER_H = 16;
    private static final int SIDE_GAP = 14;

    // Цвета Doomed для недостатков
    private static final int FLAW_ON = -2068132;
    private static final int FLAW_OFF = -7382448;
    private static final int ROW_ON_BG = 820015452;
    private static final int ROW_HOVER_BG = 419430399;
    private static final int DETAIL_BG = 1711276032;
    private static final int OVERLAY = -234420986;
    private static final int BLURB = -6643028;
    private static final int EFFECT = -3418925;

    private static final int TITLE_COLOR = 0xFF8FC8FF;
    private static final int LINE_COLOR = 0x558FC8FF;
    private static final int WARN_COLOR = 0xFFFF6B6B;

    private static long warnUntil;

    private TraitScreenCategory() {
    }

    /** Где стоит категория: одна или две колонки строк. */
    private record Layout(int[] colX, int headerY, int rowsTop, int perCol) {
    }

    private static boolean isTraitScreen(Screen screen) {
        return TRAIT_SCREEN.equals(screen.getClass().getName());
    }

    private static int detailTop(Screen screen) {
        return Math.max(131, screen.height - DETAIL_H - 32);
    }

    /** Сколько строк реально занимают основные колонки Doomed (по изменению длины списков). */
    private static int doomedRows(Screen screen) {
        int visibleRows = Math.max(3, (detailTop(screen) - LIST_TOP - 8) / ROW_H);
        int perks = 0;
        int flaws = 0;
        for (Trait t : Trait.values()) {
            if (t.isPerk()) {
                perks++;
            } else {
                flaws++;
            }
        }
        return Math.min(visibleRows, Math.max(perks, flaws));
    }

    private static Layout layout(Screen screen) {
        int width = screen.width;
        int leftX = width / 2 - COL_W - GUTTER / 2;
        int rightX = width / 2 + GUTTER / 2;
        int detailTop = detailTop(screen);
        int n = AddTrait.values().length;

        // 1. Под основными колонками (двумя колонками строк)
        int perCol = (n + 1) / 2;
        int y = LIST_TOP + doomedRows(screen) * ROW_H + 12;
        if (y + HEADER_H + perCol * ROW_H <= detailTop - 4) {
            return new Layout(new int[]{leftX, rightX}, y, y + HEADER_H, perCol);
        }
        // 2. Не влезло: справа от колонок
        int sx = rightX + COL_W + SIDE_GAP;
        if (sx + COL_W + 6 <= width && 72 + HEADER_H + n * ROW_H <= detailTop - 4) {
            return new Layout(new int[]{sx}, 72, 72 + HEADER_H, n);
        }
        // 3. Или слева
        int lx = leftX - COL_W - SIDE_GAP;
        if (lx >= 6 && 72 + HEADER_H + n * ROW_H <= detailTop - 4) {
            return new Layout(new int[]{lx}, 72, 72 + HEADER_H, n);
        }
        return null;
    }

    private static AddTrait rowAt(Layout l, double mx, double my) {
        AddTrait[] all = AddTrait.values();
        for (int i = 0; i < all.length; i++) {
            int x = l.colX()[i / l.perCol()];
            int y = l.rowsTop() + (i % l.perCol()) * ROW_H;
            if (mx >= x && mx <= x + COL_W && my >= y - 1 && my < y + ROW_H - 1) {
                return all[i];
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onRenderPost(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!isTraitScreen(screen)) {
            return;
        }
        Layout l = layout(screen);
        if (l == null) {
            return;
        }
        int mask = ((TraitSelectScreenAccessor) screen).doomedtraitsadd$getMask();
        GuiGraphics gg = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        AddTrait hovered = rowAt(l, event.getMouseX(), event.getMouseY());

        // Заголовок и линия
        int x0 = l.colX()[0];
        int x1 = l.colX()[l.colX().length - 1] + COL_W;
        gg.drawString(font, Component.translatable("doomed_traits_additions.category.title"), x0, l.headerY(), TITLE_COLOR, false);
        gg.fill(x0, l.headerY() + 11, x1, l.headerY() + 12, LINE_COLOR);

        // Строки
        AddTrait[] all = AddTrait.values();
        for (int i = 0; i < all.length; i++) {
            AddTrait t = all[i];
            int x = l.colX()[i / l.perCol()];
            int y = l.rowsTop() + (i % l.perCol()) * ROW_H;
            boolean on = AddTraits.has(mask, t);
            if (on) {
                gg.fill(x - 2, y - 1, x + COL_W, y + ROW_H - 2, ROW_ON_BG);
            } else if (t == hovered) {
                gg.fill(x - 2, y - 1, x + COL_W, y + ROW_H - 2, ROW_HOVER_BG);
            }
            int col = on ? FLAW_ON : FLAW_OFF;
            gg.drawString(font, on ? "[x]" : "[ ]", x, y, col, false);
            gg.drawString(font, Component.translatable(t.titleKey()), x + 22, y, col, false);
            String price = "+" + (-t.cost());
            gg.drawString(font, price, x + COL_W - font.width(price) - 2, y, col, false);
        }

        // Предупреждение о несовместимости
        if (System.currentTimeMillis() < warnUntil) {
            gg.drawString(font, Component.translatable("doomed_traits_additions.category.conflict"),
                x0, l.rowsTop() + l.perCol() * ROW_H + 2, WARN_COLOR, false);
        }

        // Описание наведённой черты в обычной панели Doomed
        if (hovered != null) {
            int cx = screen.width / 2;
            int dx = leftX(screen);
            int dy = detailTop(screen);
            // Закрываем подсказку «наведите курсор...», которую Doomed нарисовал сам
            gg.fill(cx - 230, dy + 3, cx + 230, dy + 17, OVERLAY);
            gg.fill(dx - 3, dy - 4, dx + 366 + 3, dy + 58 - 4, DETAIL_BG);
            gg.drawString(font, Component.translatable(hovered.titleKey()), dx, dy, FLAW_ON, false);
            dy += 11;
            gg.drawString(font, Component.translatable(hovered.blurbKey()), dx, dy, BLURB, false);
            dy += 11;
            List<FormattedCharSequence> lines = font.split(Component.translatable(hovered.effectKey()), 366);
            for (int i = 0; i < Math.min(3, lines.size()); i++) {
                gg.drawString(font, lines.get(i), dx, dy, EFFECT, false);
                dy += 10;
            }
        }
    }

    /** Левый край панели описания (как dx = leftX() у Doomed). */
    private static int leftX(Screen screen) {
        return screen.width / 2 - COL_W - GUTTER / 2;
    }

    @SubscribeEvent
    public static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (event.getButton() != 0 || !isTraitScreen(screen)) {
            return;
        }
        TraitSelectScreenAccessor acc = (TraitSelectScreenAccessor) screen;
        int mask = acc.doomedtraitsadd$getMask();

        // Клик по нашей строке
        Layout l = layout(screen);
        if (l != null) {
            AddTrait t = rowAt(l, event.getMouseX(), event.getMouseY());
            if (t != null) {
                int next = mask ^ t.bit();
                if (AddTraits.conflicts(next)) {
                    warn();
                } else {
                    acc.doomedtraitsadd$setMask(next);
                    acc.doomedtraitsadd$refresh();
                    ClientSfx.select();
                }
                event.setCanceled(true);
                return;
            }
        }

        // Клик по «Сообразительности» при выбранном Слабоумии: блокируем
        if (AddTraits.has(mask, AddTrait.DEMENTIA)) {
            Trait clicked = acc.doomedtraitsadd$traitAt(event.getMouseX(), event.getMouseY());
            if (clicked == Trait.BRIGHT) {
                warn();
                event.setCanceled(true);
            }
        }
    }

    private static void warn() {
        warnUntil = System.currentTimeMillis() + 2500L;
    }
}
