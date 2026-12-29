package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Общая отрисовка экранных эффектов. */
final class Fx {
    static final ResourceLocation VIGNETTE = tex("fx_vignette");
    static final ResourceLocation VEINS = tex("fx_veins");
    static final ResourceLocation EYES = tex("fx_eyes");
    static final ResourceLocation SHADOW = tex("fx_shadow");

    private Fx() {
    }

    static ResourceLocation tex(String name) {
        return new ResourceLocation(DoomedTraitsAdditions.MOD_ID, "textures/gui/" + name + ".png");
    }

    static int argb(float alpha, int rgb) {
        return (int) (Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F) << 24 | rgb;
    }

    /** Картинка tw x th, растянутая в прямоугольник и подкрашенная цветом rgb с прозрачностью alpha. */
    static void draw(GuiGraphics gg, ResourceLocation tex, int x, int y, int w, int h, int tw, int th, int rgb, float alpha) {
        if (alpha <= 0.01F) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        gg.setColor((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F, Math.min(1.0F, alpha));
        gg.blit(tex, x, y, w, h, 0.0F, 0.0F, tw, th, tw, th);
        gg.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Мягкое затемнение краёв экрана. */
    static void vignette(GuiGraphics gg, int w, int h, int rgb, float alpha) {
        draw(gg, VIGNETTE, 0, 0, w, h, 256, 256, rgb, alpha);
    }

    /** Туннельное зрение: k = 0..1, чем больше, тем уже видимое окно. */
    static void tunnel(GuiGraphics gg, int w, int h, float k) {
        float scale = 1.9F - 1.3F * k;
        int tw = (int) (w * scale);
        int th = (int) (h * scale);
        int x = (w - tw) / 2;
        int y = (h - th) / 2;
        draw(gg, VIGNETTE, x, y, tw, th, 256, 256, 0x000000, k * 1.3F);
        int black = argb(k * 1.3F, 0x000000);
        if (x > 0) {
            gg.fill(0, 0, x, h, black);
            gg.fill(x + tw, 0, w, h, black);
        }
        if (y > 0) {
            gg.fill(Math.max(0, x), 0, Math.min(w, x + tw), y, black);
            gg.fill(Math.max(0, x), y + th, Math.min(w, x + tw), h, black);
        }
    }

    /** Веки закрываются: k = 0 открыты, 1 полностью закрыты. */
    static void eyelids(GuiGraphics gg, int w, int h, float k) {
        int lid = (int) (h * 0.5F * Math.min(1.0F, k));
        int soft = h / 8;
        gg.fill(0, 0, w, lid, 0xFF000000);
        gg.fill(0, h - lid, w, h, 0xFF000000);
        if (k < 1.0F && lid > 0) {
            gg.fillGradient(0, lid, w, lid + soft, 0xFF000000, 0);
            gg.fillGradient(0, h - lid - soft, w, h - lid, 0, 0xFF000000);
        }
    }
}
