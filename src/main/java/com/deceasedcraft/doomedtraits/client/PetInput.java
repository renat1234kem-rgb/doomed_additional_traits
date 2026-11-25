package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.net.C2SPetFriendPacket;
import com.deceasedcraft.doomedtraits.net.ModNet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** ПКМ пустой рукой в воздух: спрашиваем у сервера, нет ли рядом друга, которого можно погладить. */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PetInput {
    private static long lastSent;

    private PetInput() {
    }

    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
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
