package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Слепой: густой туман ограничивает дальность видимости одним чанком (в очках чуть дальше). */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class BlindClient {
    private static final float BASE_FOG_DISTANCE = 16.0F;   // 1 чанк
    private static final float GLASSES_FOG_DISTANCE = 40.0F;

    private BlindClient() {
    }

    private static boolean wearsGlasses(Minecraft mc) {
        if (mc.player == null) {
            return false;
        }
        ItemStack head = mc.player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.isEmpty()) {
            return false;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(head.getItem());
        if (key == null) {
            return false;
        }
        String path = key.getPath();
        return path.contains("glasses") || path.contains("goggles") || path.contains("spectacle") || path.contains("monocle");
    }

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        if (!ClientTraits.has(AddTrait.BLIND) || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) {
            return;
        }
        float far = wearsGlasses(Minecraft.getInstance()) ? GLASSES_FOG_DISTANCE : BASE_FOG_DISTANCE;
        if (event.getFarPlaneDistance() > far) {
            event.setFarPlaneDistance(far);
            event.setNearPlaneDistance(far * 0.2F);
            event.setCanceled(true);
        }
    }
}
