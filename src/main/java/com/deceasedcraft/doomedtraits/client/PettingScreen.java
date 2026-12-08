package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.net.C2SActionPacket;
import com.deceasedcraft.doomedtraits.net.ModNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Мини-игра «погладить друга»: подведи руку к голове, зажми ЛКМ и води из стороны в сторону, пока шкала не заполнится.
 */
public final class PettingScreen extends Screen {
    private static final ResourceLocation HEAD = new ResourceLocation(DoomedTraitsAdditions.MOD_ID, "textures/gui/pet_head.png");
    private static final ResourceLocation HAND = new ResourceLocation(DoomedTraitsAdditions.MOD_ID, "textures/gui/pet_hand.png");
    private static final int HEAD_SIZE = 160;
    private static final int HAND_SIZE = 48;
    /** Сколько пикселей движения мыши по голове нужно набрать. */
    private static final double STROKE_GOAL = 1100.0;

    private double progress;
    private boolean holding;
    private boolean done;
    private int closeIn = -1;
    private long wiggleStart;

    private PettingScreen() {
        super(Component.translatable("doomed_traits_additions.pet.title"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new PettingScreen());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int headX() {
        return (this.width - HEAD_SIZE) / 2;
    }

    private int headY() {
        return (this.height - HEAD_SIZE) / 2 - 10;
    }

    private boolean overHead(double mx, double my) {
        return mx >= headX() && mx <= headX() + HEAD_SIZE && my >= headY() && my <= headY() + HEAD_SIZE;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            holding = true;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) {
            holding = false;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (button == 0 && holding && !done && overHead(mx, my)) {
            progress += Math.abs(dx) + Math.abs(dy) * 0.3;
            if (progress >= STROKE_GOAL) {
                done = true;
                closeIn = 18;
                ModNet.CHANNEL.sendToServer(new C2SActionPacket(C2SActionPacket.Action.PET_RESULT, true));
            }
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public void tick() {
        if (closeIn >= 0 && --closeIn < 0) {
            this.onClose();
        }
    }

    @Override
    public void render(GuiGraphics gg, int mx, int my, float partial) {
        gg.fill(0, 0, this.width, this.height, 0x88000000);
        double k = Math.min(1.0, progress / STROKE_GOAL);
        // голова слегка «подставляется» под руку
        int wiggle = holding && overHead(mx, my) ? (int) (Math.sin((System.currentTimeMillis() - wiggleStart) / 60.0) * 2) : 0;
        gg.blit(HEAD, headX() + wiggle, headY(), HEAD_SIZE, HEAD_SIZE, 0.0F, 0.0F, 64, 64, 64, 64);

        // шкала
        int bw = 160;
        int bx = (this.width - bw) / 2;
        int by = headY() + HEAD_SIZE + 12;
        gg.fill(bx - 1, by - 1, bx + bw + 1, by + 7, 0xFF000000);
        gg.fill(bx, by, bx + bw, by + 6, 0xFF2A2A2A);
        gg.fill(bx, by, bx + (int) (bw * k), by + 6, 0xFFE8B4D0);

        gg.drawCenteredString(this.font,
            Component.translatable(done ? "doomed_traits_additions.pet.done" : "doomed_traits_additions.pet.hint"),
            this.width / 2, by + 14, 0xFFFFFFFF);

        // рука
        gg.blit(HAND, mx - HAND_SIZE / 3, my - HAND_SIZE / 6, HAND_SIZE, HAND_SIZE, 0.0F, 0.0F, 32, 32, 32, 32);
        if (holding && wiggleStart == 0) {
            wiggleStart = System.currentTimeMillis();
        }
    }
}
