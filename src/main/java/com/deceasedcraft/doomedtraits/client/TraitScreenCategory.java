package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.mixin.TraitSelectScreenAccessor;
import com.deceasedcraft.doomedtraits.net.C2SDraftPacket;
import com.deceasedcraft.doomedtraits.net.ModNet;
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
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Экран выбора черт Doomed с переключателем режимов (кнопка вверху слева):
 *  - режим «Doomed»: обычный экран;
 *  - режим «дополнения»: строки Doomed скрыты, на их месте наши черты (перки слева, недостатки справа, скролл колесом),
 *    а баланс сверху по-прежнему считает Doomed (мы кодируем цену наших черт в его маску).
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TraitScreenCategory {
    private static final String TRAIT_SCREEN = "net.mattlives.doomedmatu.client.screen.TraitSelectScreen";

    // Раскладка TraitSelectScreen (Doomed 0.4.7.x)
    private static final int ROW_H = 13;
    private static final int LIST_TOP = 84;
    private static final int HEADER_Y = 72;
    private static final int DETAIL_H = 58;
    private static final int COL_W = 176;
    private static final int GUTTER = 14;

    // Кнопка переключения режима
    private static final int BTN_X = 8;
    private static final int BTN_Y = 8;
    private static final int BTN_W = 214;
    private static final int BTN_H = 16;

    // Цвета Doomed
    private static final int PERK_ON = -6301280;
    private static final int PERK_OFF = -9531536;
    private static final int FLAW_ON = -2068132;
    private static final int FLAW_OFF = -7382448;
    private static final int PERK_ON_BG = 815782304;
    private static final int FLAW_ON_BG = 820015452;
    private static final int ROW_HOVER_BG = 419430399;
    private static final int DETAIL_BG = 1711276032;
    private static final int OVERLAY = -234420986;
    private static final int BLURB = -6643028;
    private static final int EFFECT = -3418925;
    private static final int TRACK = -13487561;
    private static final int WARN_COLOR = 0xFFFF6B6B;
    private static final int ACCENT = 0xFF8FC8FF;

    private static boolean additions;
    private static Screen current;
    private static int draft;
    private static int scrollPerk;
    private static int scrollFlaw;
    private static long warnUntil;
    private static Component warnText = Component.empty();

    private TraitScreenCategory() {
    }

    public static boolean additionsMode() {
        return additions;
    }

    private record Layout(int perkX, int flawX, int rowsTop, int rows) {
    }

    private static boolean isTraitScreen(Screen screen) {
        return TRAIT_SCREEN.equals(screen.getClass().getName());
    }

    private static int detailTop(Screen screen) {
        return Math.max(131, screen.height - DETAIL_H - 32);
    }

    private static Layout layout(Screen screen) {
        int perkX = screen.width / 2 - COL_W - GUTTER / 2;
        int flawX = screen.width / 2 + GUTTER / 2;
        int rows = Math.max(3, (detailTop(screen) - LIST_TOP - 8) / ROW_H);
        return new Layout(perkX, flawX, LIST_TOP, rows);
    }

    private static int maxScroll(List<AddTrait> list, Layout l) {
        return Math.max(0, list.size() - l.rows());
    }

    private static boolean overButton(double mx, double my) {
        return mx >= BTN_X && mx <= BTN_X + BTN_W && my >= BTN_Y && my <= BTN_Y + BTN_H;
    }

    private static AddTrait rowAt(Layout l, double mx, double my) {
        if (my < l.rowsTop() || my >= l.rowsTop() + l.rows() * ROW_H) {
            return null;
        }
        int row = (int) ((my - l.rowsTop()) / ROW_H);
        if (mx >= l.perkX() && mx <= l.perkX() + COL_W) {
            int idx = scrollPerk + row;
            return idx < AddTrait.perks().size() ? AddTrait.perks().get(idx) : null;
        }
        if (mx >= l.flawX() && mx <= l.flawX() + COL_W) {
            int idx = scrollFlaw + row;
            return idx < AddTrait.flaws().size() ? AddTrait.flaws().get(idx) : null;
        }
        return null;
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!isTraitScreen(screen) || current == screen) {
            return;
        }
        current = screen;
        draft = 0;
        scrollPerk = 0;
        scrollFlaw = 0;
        TraitSelectScreenAccessor acc = (TraitSelectScreenAccessor) screen;
        acc.doomedtraitsadd$setMask(acc.doomedtraitsadd$getMask() & ~AddTraits.OUR_BITS);
        ModNet.CHANNEL.sendToServer(new C2SDraftPacket(0));
    }

    // LOWEST: рисуем последними, поверх чужих надписей (например, слоя FancyMenu)
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPost(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!isTraitScreen(screen)) {
            return;
        }
        TraitSelectScreenAccessor acc = (TraitSelectScreenAccessor) screen;
        GuiGraphics gg = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        int mx = event.getMouseX();
        int my = event.getMouseY();
        int cx = screen.width / 2;
        int dy = detailTop(screen);
        Layout l = layout(screen);

        // Текст, нарисованный раньше (в т.ч. подсказка Doomed), в GUI может оказаться поверх наших плашек из-за пакетной
        // отрисовки; поднимаем всё наше по оси Z, чтобы мы гарантированно были сверху.
        gg.pose().pushPose();
        gg.pose().translate(0.0F, 0.0F, 400.0F);

        AddTrait hovered = null;
        if (additions) {
            // Прячем строки и заголовки Doomed (двойной слой, чтобы не просвечивали)
            int x0 = l.perkX() - 8;
            int x1 = l.flawX() + COL_W + 14;
            for (int i = 0; i < 2; i++) {
                gg.fill(x0, HEADER_Y - 2, x1, dy - 2, OVERLAY);
            }
            hovered = rowAt(l, mx, my);
            scrollPerk = Math.min(scrollPerk, maxScroll(AddTrait.perks(), l));
            scrollFlaw = Math.min(scrollFlaw, maxScroll(AddTrait.flaws(), l));
            gg.drawString(font, Component.translatable("doomed_traits_additions.category.perks"), l.perkX(), HEADER_Y, PERK_ON, false);
            gg.drawString(font, Component.translatable("doomed_traits_additions.category.flaws"), l.flawX(), HEADER_Y, FLAW_ON, false);
            drawColumn(gg, font, AddTrait.perks(), l.perkX(), scrollPerk, l, hovered);
            drawColumn(gg, font, AddTrait.flaws(), l.flawX(), scrollFlaw, l, hovered);
        }
        // Предупреждение о несовместимых чертах: в обоих режимах (раньше в режиме Doomed клик молча не срабатывал)
        if (System.currentTimeMillis() < warnUntil) {
            gg.drawString(font, warnText, l.perkX(), l.rowsTop() + l.rows() * ROW_H + 2, WARN_COLOR, false);
        }

        // Подсказка «Наведите курсор...» убирается, когда курсор на какой-либо черте.
        if (hovered != null || acc.doomedtraitsadd$getHovered() != null) {
            int hx0 = Math.max(0, cx - 260);
            int hx1 = Math.min(screen.width, cx + 260);
            gg.fill(hx0, screen.height - 36, hx1, screen.height - 16, OVERLAY);
            if (hovered != null) {
                gg.fill(hx0, dy + 2, hx1, dy + 19, OVERLAY);
            }
        }

        if (hovered != null) {
            int dx = l.perkX();
            gg.fill(dx - 3, dy - 4, dx + 366 + 3, dy + 58 - 4, DETAIL_BG);
            gg.drawString(font, Component.translatable(hovered.titleKey()), dx, dy, hovered.isPerk() ? PERK_ON : FLAW_ON, false);
            dy += 11;
            gg.drawString(font, Component.translatable(hovered.blurbKey()), dx, dy, BLURB, false);
            dy += 11;
            List<FormattedCharSequence> lines = font.split(Component.translatable(hovered.effectKey()), 366);
            for (int i = 0; i < Math.min(3, lines.size()); i++) {
                gg.drawString(font, lines.get(i), dx, dy, EFFECT, false);
                dy += 10;
            }
        }

        // Кнопка режима
        boolean over = overButton(mx, my);
        gg.fill(BTN_X, BTN_Y, BTN_X + BTN_W, BTN_Y + BTN_H, over ? 0xCC2A3A4A : 0xCC141C24);
        gg.fill(BTN_X, BTN_Y, BTN_X + BTN_W, BTN_Y + 1, ACCENT);
        gg.fill(BTN_X, BTN_Y + BTN_H - 1, BTN_X + BTN_W, BTN_Y + BTN_H, ACCENT);
        gg.fill(BTN_X, BTN_Y, BTN_X + 1, BTN_Y + BTN_H, ACCENT);
        gg.fill(BTN_X + BTN_W - 1, BTN_Y, BTN_X + BTN_W, BTN_Y + BTN_H, ACCENT);
        gg.drawString(font,
            Component.translatable(additions ? "doomed_traits_additions.toggle.additions" : "doomed_traits_additions.toggle.vanilla"),
            BTN_X + 6, BTN_Y + 4, ACCENT, false);

        gg.pose().popPose();
    }

    private static void drawColumn(GuiGraphics gg, Font font, List<AddTrait> list, int x, int scroll, Layout l, AddTrait hovered) {
        for (int i = 0; i < l.rows(); i++) {
            int idx = scroll + i;
            if (idx >= list.size()) {
                break;
            }
            AddTrait t = list.get(idx);
            int y = l.rowsTop() + i * ROW_H;
            boolean on = AddTraits.has(draft, t);
            boolean perk = t.isPerk();
            if (on) {
                gg.fill(x - 2, y - 1, x + COL_W, y + ROW_H - 2, perk ? PERK_ON_BG : FLAW_ON_BG);
            } else if (t == hovered) {
                gg.fill(x - 2, y - 1, x + COL_W, y + ROW_H - 2, ROW_HOVER_BG);
            }
            int col = on ? (perk ? PERK_ON : FLAW_ON) : (perk ? PERK_OFF : FLAW_OFF);
            gg.drawString(font, on ? "[x]" : "[ ]", x, y, col, false);
            gg.drawString(font, Component.translatable(t.titleKey()), x + 22, y, col, false);
            String price = perk ? "-" + t.cost() : "+" + (-t.cost());
            gg.drawString(font, price, x + COL_W - font.width(price) - 6, y, col, false);
        }
        if (list.size() > l.rows()) {
            int trackTop = l.rowsTop();
            int trackH = l.rows() * ROW_H - 2;
            int x0 = x + COL_W + 2;
            gg.fill(x0, trackTop, x0 + 1, trackTop + trackH, TRACK);
            int thumbH = Math.max(8, trackH * l.rows() / list.size());
            int max = list.size() - l.rows();
            int thumbY = trackTop + (trackH - thumbH) * scroll / Math.max(1, max);
            gg.fill(x0 - 1, thumbY, x0 + 2, thumbY + thumbH, PERK_OFF);
        }
    }

    @SubscribeEvent
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        Screen screen = event.getScreen();
        if (!additions || !isTraitScreen(screen)) {
            return;
        }
        Layout l = layout(screen);
        double mx = event.getMouseX();
        double my = event.getMouseY();
        if (my < l.rowsTop() || my >= l.rowsTop() + l.rows() * ROW_H) {
            return;
        }
        int dir = event.getScrollDelta() > 0 ? -1 : 1;
        if (mx >= l.perkX() && mx <= l.perkX() + COL_W + 6) {
            scrollPerk = Math.max(0, Math.min(maxScroll(AddTrait.perks(), l), scrollPerk + dir));
            event.setCanceled(true);
        } else if (mx >= l.flawX() && mx <= l.flawX() + COL_W + 6) {
            scrollFlaw = Math.max(0, Math.min(maxScroll(AddTrait.flaws(), l), scrollFlaw + dir));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (event.getButton() != 0 || !isTraitScreen(screen)) {
            return;
        }
        TraitSelectScreenAccessor acc = (TraitSelectScreenAccessor) screen;

        if (overButton(event.getMouseX(), event.getMouseY())) {
            additions = !additions;
            ClientSfx.select();
            event.setCanceled(true);
            return;
        }

        int mask = acc.doomedtraitsadd$getMask();
        if (additions) {
            Layout l = layout(screen);
            AddTrait t = rowAt(l, event.getMouseX(), event.getMouseY());
            if (t != null) {
                int next = draft ^ t.bit();
                Component conflict = AddTraits.conflict(next, mask);
                if (conflict != null) {
                    warn(conflict);
                } else {
                    draft = next;
                    acc.doomedtraitsadd$setMask(AddTraits.withCost(mask, draft));
                    acc.doomedtraitsadd$refresh();
                    ModNet.CHANNEL.sendToServer(new C2SDraftPacket(draft));
                    ClientSfx.select();
                }
                event.setCanceled(true);
            }
            return;
        }

        // Режим Doomed: нельзя включить черту Doomed, несовместимую с уже выбранными нашими
        Trait clicked = acc.doomedtraitsadd$traitAt(event.getMouseX(), event.getMouseY());
        if (clicked != null && (mask & clicked.bit()) == 0) {
            Component conflict = AddTraits.conflict(draft, mask | clicked.bit());
            if (conflict != null) {
                warn(conflict);
                event.setCanceled(true);
            }
        }
    }

    private static void warn(Component text) {
        warnText = text;
        warnUntil = System.currentTimeMillis() + 2500L;
    }
}
