package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.net.C2SHitFriendPacket;
import com.deceasedcraft.doomedtraits.net.C2SPetFriendPacket;
import com.deceasedcraft.doomedtraits.net.ModNet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** ПКМ пустой рукой в воздух: спросить у сервера, нет ли рядом друга, которого можно погладить. ЛКМ в воздух: вдруг ударили друга. */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PetInput {
    private static long lastSent;
    private static long lastHit;

    private PetInput() {
    }

    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.isAttack() && mc.player != null && mc.screen == null
            && (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS)) {
            long now = System.currentTimeMillis();
            if (now - lastHit >= 400) {
                lastHit = now;
                ModNet.CHANNEL.sendToServer(new C2SHitFriendPacket());
            }
            return;
        }
        if (!event.isUseItem() || mc.player == null || mc.screen != null || !mc.player.getMainHandItem().isEmpty()) {
            return;
        }
        if (mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS) {
            return;
        }
        long t = System.currentTimeMillis();
        if (t - lastSent < 800) {
            return;
        }
        lastSent = t;
        ModNet.CHANNEL.sendToServer(new C2SPetFriendPacket());
    }
}
