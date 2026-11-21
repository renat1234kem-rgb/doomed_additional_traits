package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CFxPacket;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Останавливает все наши эффекты: после /doomedheal, респауна и т. п. */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EffectReset {
    private EffectReset() {
    }

    public static void clearAll(ServerPlayer sp) {
        DoomedDataUtil.get(sp).ifPresent(MoodEffects::forget);
        SchizoManager.clearEffects(sp);
        ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new S2CFxPacket(S2CFxPacket.CLEAR_ALL, 0, 0));
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            clearAll(sp);
            TraitSync.forget(sp.getUUID());
        }
    }
}
