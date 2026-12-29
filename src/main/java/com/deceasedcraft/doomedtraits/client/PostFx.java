package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;

/** Ванильный пост-шейдер по нашему json: создаётся при первом кадре, подстраивается под размер окна. */
final class PostFx {
    private final ResourceLocation json;
    private PostChain chain;
    private boolean failed;
    private int width;
    private int height;

    PostFx(String name) {
        json = new ResourceLocation(DoomedTraitsAdditions.MOD_ID, "shaders/post/" + name + ".json");
    }

    void process(float partialTick) {
        if (failed) {
            return; // например, шейдеры Oculus: остаются только обычные эффекты поверх экрана
        }
        Minecraft mc = Minecraft.getInstance();
        try {
            if (chain == null) {
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), mc.getMainRenderTarget(), json);
                width = -1;
            }
            if (width != mc.getWindow().getWidth() || height != mc.getWindow().getHeight()) {
                width = mc.getWindow().getWidth();
                height = mc.getWindow().getHeight();
                chain.resize(width, height);
            }
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.resetTextureMatrix();
            chain.process(partialTick);
            mc.getMainRenderTarget().bindWrite(true);
            RenderSystem.enableBlend();
        } catch (Throwable t) {
            failed = true;
            close();
            DoomedTraitsAdditions.LOGGER.warn("Не удалось включить пост-шейдер {}", json, t);
        }
    }

    void close() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
    }
}
