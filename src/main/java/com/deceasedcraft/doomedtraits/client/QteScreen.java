package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.net.C2SActionPacket;
import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.QteType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

/**
 * Мини-игры на реакцию: оружие у виска (комбинация клавиш), пауки (A/D по очереди), сбой сердца (пробел в такт).
 * Пока экран открыт, персонаж не двигается. Результат уходит на сервер.
 */
public final class QteScreen extends Screen {
    private static final ResourceLocation HEAD = Fx.tex("qte_head");
    private static final ResourceLocation GUN = Fx.tex("qte_gun");
    private static final ResourceLocation SPIDER = Fx.tex("qte_spider");
    private static final ResourceLocation HEART = Fx.tex("qte_heart");

    private static final int[] COMBO_KEYS = {GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_D};
    private static final String[] COMBO_NAMES = {"W", "A", "S", "D"};
    private static final int COMBO_LENGTH = 6;
    private static final int ERROR_PENALTY_TICKS = 12;
    private static final int SHAKES_NEEDED = 22;
    private static final int BEATS = 4;
    private static final int HITS_NEEDED = 3;
    /** Первый удар и промежуток между ударами, тиков. */
    private static final int FIRST_BEAT = 35;
    private static final int BEAT_GAP = 24;
    private static final float BEAT_WINDOW = 4.0F;

    private final QteType type;
    private final RandomSource random = RandomSource.create();
    private final Set<Integer> held = new HashSet<>();
    private final int[] combo = new int[COMBO_LENGTH];
    private final boolean[] beatDone = new boolean[BEATS];
    private int age;
    private int ticksLeft;
    private int progress;
    private int lastKey;
    private int flash;
    private int hits;
    private boolean done;

    QteScreen(QteType type) {
        super(Component.empty());
        this.type = type;
        this.ticksLeft = type.ticks;
        for (int i = 0; i < combo.length; i++) {
            combo[i] = random.nextInt(COMBO_KEYS.length);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private void sound(SoundEvent sound, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    private void finish(boolean success) {
        if (done) {
            return;
        }
        done = true;
        ModNet.CHANNEL.sendToServer(new C2SActionPacket(C2SActionPacket.Action.QTE_RESULT, success));
        minecraft.setScreen(null);
    }

    @Override
    public void tick() {
        age++;
        ticksLeft--;
        flash = Math.max(0, flash - 1);
        if (type == QteType.HEART) {
            for (int i = 0; i < BEATS; i++) {
                if (age == FIRST_BEAT + i * BEAT_GAP) {
                    sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.8F);
                }
            }
            if (age > FIRST_BEAT + (BEATS - 1) * BEAT_GAP + BEAT_WINDOW) {
                finish(hits >= HITS_NEEDED);
                return;
            }
        }
        if (ticksLeft <= 0) {
            finish(type == QteType.HEART && hits >= HITS_NEEDED);
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (!held.add(key) || done) {
            return true; // автоповтор удерживаемой клавиши не считается
        }
        switch (type) {
            case GUN -> {
                int index = -1;
                for (int i = 0; i < COMBO_KEYS.length; i++) {
                    if (COMBO_KEYS[i] == key) {
                        index = i;
                    }
                }
                if (index < 0) {
                    return true;
                }
                if (index == combo[progress]) {
                    sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F + progress * 0.12F);
                    if (++progress >= COMBO_LENGTH) {
                        finish(true);
                    }
                } else {
                    ticksLeft -= ERROR_PENALTY_TICKS;
                    flash = 8;
                    sound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F);
                }
            }
            case SPIDERS -> {
                if ((key == GLFW.GLFW_KEY_A || key == GLFW.GLFW_KEY_D) && key != lastKey) {
                    lastKey = key;
                    flash = 3;
                    sound(SoundEvents.SPIDER_STEP, 1.6F);
                    if (++progress >= SHAKES_NEEDED) {
                        finish(true);
                    }
                }
            }
            case HEART -> {
                if (key != GLFW.GLFW_KEY_SPACE) {
                    return true;
                }
                for (int i = 0; i < BEATS; i++) {
                    if (!beatDone[i] && Math.abs(age - (FIRST_BEAT + i * BEAT_GAP)) <= BEAT_WINDOW) {
                        beatDone[i] = true;
                        hits++;
                        sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F);
                        return true;
                    }
                }
                flash = 8;
                hits--; // нажатие мимо такта
            }
        }
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        held.remove(key);
        return true;
    }

    // ---------- отрисовка ----------

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        int cx = width / 2;
        int cy = height / 2;
        float danger = 1.0F - Math.max(0, ticksLeft - partialTick) / type.ticks;
        gg.fill(0, 0, width, height, 0x60000000);
        Fx.vignette(gg, width, height, flash > 0 && type != QteType.SPIDERS ? 0x900000 : 0x000000, 0.7F + 0.3F * danger);

        String key = "doomed_traits_additions.qte." + type.name().toLowerCase(java.util.Locale.ROOT);
        int pulse = 190 + (int) (65 * Math.abs(Math.sin((age + partialTick) * 0.35)));
        gg.drawCenteredString(font, Component.translatable(key), cx, cy - 78, 0xFF000000 | pulse << 16 | 0x3030);

        switch (type) {
            case GUN -> renderGun(gg, cx, cy, danger, partialTick);
            case SPIDERS -> renderSpiders(gg, cx, cy, partialTick);
            case HEART -> renderHeart(gg, cx, cy, partialTick);
        }

        int bar = (int) (160 * (1.0F - danger));
        gg.fill(cx - 81, cy + 78, cx + 81, cy + 84, 0xC0000000);
        gg.fill(cx - 80, cy + 79, cx - 80 + Math.max(0, bar), cy + 83, 0xFFD03030);
    }

    /** Клавиша на экране; ширина подстраивается под подпись. */
    private void keyCap(GuiGraphics gg, int x, int y, String name, int border, int text) {
        int w = Math.max(20, font.width(name) + 12);
        gg.fill(x, y, x + w, y + 20, 0xE0101010);
        gg.renderOutline(x, y, w, 20, border);
        gg.drawCenteredString(font, name, x + w / 2, y + 6, text);
    }

    private void renderGun(GuiGraphics gg, int cx, int cy, float danger, float partialTick) {
        Fx.draw(gg, HEAD, cx - 80, cy - 62, 96, 96, 48, 48, 0xFFFFFF, 1.0F);
        // дуло у виска; каждая верная клавиша отводит руку, ошибка и время её подводят
        float tremble = (float) Math.sin((age + partialTick) * 2.3) * (0.5F + 2.5F * danger);
        int x = cx - 4 + progress * 14 + (flash > 0 ? -5 : 0);
        Fx.draw(gg, GUN, x, cy - 40 + Math.round(tremble), 96, 48, 48, 24, 0xFFFFFF, 1.0F);
        for (int i = 0; i < COMBO_LENGTH; i++) {
            int bx = cx - COMBO_LENGTH * 12 + i * 24 + 2;
            boolean current = i == progress;
            int lift = current ? Math.round((float) Math.abs(Math.sin((age + partialTick) * 0.4)) * 3) : 0;
            keyCap(gg, bx, cy + 48 - lift, COMBO_NAMES[combo[i]],
                i < progress ? 0xFF40C060 : current ? 0xFFFFFFFF : 0xFF606060,
                i < progress ? 0xFF40C060 : current ? 0xFFFFFF40 : 0xFF909090);
        }
    }

    private void renderSpiders(GuiGraphics gg, int cx, int cy, float partialTick) {
        float t = age + partialTick;
        for (int i = progress; i < SHAKES_NEEDED; i++) {
            float radius = 14 + i * 37 % 60;
            float angle = i * 2.4F + t * (i % 2 == 0 ? 0.04F : -0.05F);
            int x = cx + Math.round((float) Math.cos(angle) * radius * 1.6F) - 8;
            int y = cy - 14 + Math.round((float) Math.sin(angle) * radius * 0.7F + (float) Math.sin(t * 0.9F + i) * 2) - 8;
            Fx.draw(gg, SPIDER, x + (flash > 0 ? (i % 2 == 0 ? 3 : -3) : 0), y, 16, 16, 16, 16, 0xFFFFFF, 1.0F);
        }
        boolean a = lastKey != GLFW.GLFW_KEY_A;
        keyCap(gg, cx - 26, cy + 48, "A", a ? 0xFFFFFFFF : 0xFF505050, a ? 0xFFFFFF40 : 0xFF808080);
        keyCap(gg, cx + 6, cy + 48, "D", a ? 0xFF505050 : 0xFFFFFFFF, a ? 0xFF808080 : 0xFFFFFF40);
    }

    private void ring(GuiGraphics gg, int cx, int cy, float radius, int color) {
        for (int i = 0; i < 90; i++) {
            double a = i * Math.PI / 45.0;
            int x = cx + (int) Math.round(Math.cos(a) * radius);
            int y = cy + (int) Math.round(Math.sin(a) * radius);
            gg.fill(x - 1, y - 1, x + 1, y + 1, color);
        }
    }

    private void renderHeart(GuiGraphics gg, int cx, int cy, float partialTick) {
        float t = age + partialTick;
        int size = 32;
        ring(gg, cx, cy - 10, 30, flash > 0 ? 0xFFD03030 : 0xFFE0E0E0);
        for (int i = 0; i < BEATS; i++) {
            float until = FIRST_BEAT + i * BEAT_GAP - t;
            if (Math.abs(until) <= BEAT_WINDOW) {
                size = 40;
            }
            if (!beatDone[i] && until > -BEAT_WINDOW && until < 30) {
                ring(gg, cx, cy - 10, 30 + until * 2.0F, Math.abs(until) <= BEAT_WINDOW ? 0xFF40E060 : 0xFFD04040);
            }
            gg.fill(cx - BEATS * 7 + i * 14 + 2, cy + 34, cx - BEATS * 7 + i * 14 + 12, cy + 40,
                beatDone[i] ? 0xFF40C060 : until < -BEAT_WINDOW ? 0xFF802020 : 0xFF505050);
        }
        Fx.draw(gg, HEART, cx - size / 2, cy - 10 - size / 2, size, size, 16, 16, 0xFFFFFF, 1.0F);
        keyCap(gg, cx - 20, cy + 50, "SPACE", 0xFFFFFFFF, 0xFFFFFF40);
    }
}
