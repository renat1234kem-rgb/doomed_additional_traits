package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.config.ClientConfig;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Слепой: густой туман ограничивает дальность видимости одним чанком (в очках чуть дальше). */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class BlindClient {
    private static final float BASE_FOG_DISTANCE = 16.0F;   // 1 чанк
    private static final float GLASSES_FOG_DISTANCE = 40.0F;

    // --- Distant Horizons: его дальние участки рисуются мимо ванильного тумана, поэтому на время черты его выключаем ---
    private static boolean dhDisabled;
    private static Object dhPrevious;
    private static boolean dhFailed;

    // --- Oculus / Iris: шейдеры заменяют туман, поэтому на время черты выключаем их через API ---
    private static boolean shadersOff;
    private static boolean shadersPrevious = true;
    private static boolean shadersFailed;

    private BlindClient() {
    }

    private static Object irisApi() throws Exception {
        for (String name : new String[]{"net.irisshaders.iris.api.v0.IrisApi", "net.coderbot.iris.api.v0.IrisApi"}) {
            try {
                return Class.forName(name).getMethod("getInstance").invoke(null);
            } catch (ClassNotFoundException ignored) {
                // пробуем следующий вариант
            }
        }
        return null;
    }

    private static void setShaders(boolean enable) {
        try {
            Object api = irisApi();
            if (api == null) {
                shadersFailed = true;
                return;
            }
            Object config = call(api, "getConfig");
            if (!enable) {
                if (!(Boolean) call(api, "isShaderPackInUse")) {
                    return;
                }
                shadersPrevious = (Boolean) call(config, "areShadersEnabled");
                call(config, "setShadersEnabledAndApply", Boolean.FALSE);
                shadersOff = true;
            } else {
                call(config, "setShadersEnabledAndApply", shadersPrevious);
                shadersOff = false;
            }
        } catch (Throwable t) {
            shadersFailed = true;
            DoomedTraitsAdditions.LOGGER.warn("Не удалось управлять шейдерами Oculus/Iris (Слепой с шейдерами работать не будет)", t);
        }
    }

    // --- шейдеры включены: вместо тумана уменьшаем дальность прорисовки ---
    private static boolean renderReduced;
    private static int renderPrevious = -1;
    private static boolean shadersInUse;
    private static int shaderCheckTick;

    private static boolean detectShaders() {
        try {
            Object api = irisApi();
            return api != null && (Boolean) call(api, "isShaderPackInUse");
        } catch (Throwable t) {
            return false;
        }
    }

    @SubscribeEvent
    public static void onRenderDistanceTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean blind = mc.player != null && ClientTraits.has(AddTrait.BLIND) && ClientConfig.blindReducesRenderDistance();
        if (++shaderCheckTick >= 20) {
            shaderCheckTick = 0;
            shadersInUse = blind && detectShaders();
        }
        if (blind && shadersInUse) {
            int target = wearsGlasses(mc) ? 3 : 2;
            if (!renderReduced) {
                renderPrevious = mc.options.renderDistance().get();
                renderReduced = true;
            }
            if (mc.options.renderDistance().get() != target) {
                mc.options.renderDistance().set(target);
            }
        } else if (renderReduced) {
            restoreRenderDistance(mc);
        }
    }

    private static void restoreRenderDistance(Minecraft mc) {
        renderReduced = false;
        if (renderPrevious > 0 && mc.options.renderDistance().get() != renderPrevious) {
            mc.options.renderDistance().set(renderPrevious);
        }
    }

    @SubscribeEvent
    public static void onShaderTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || shadersFailed) {
            return;
        }
        boolean want = ClientTraits.has(AddTrait.BLIND) && ClientConfig.blindDisablesShaders();
        if (want && !shadersOff) {
            setShaders(false);
        } else if (!want && shadersOff) {
            setShaders(true);
        }
    }

    private static Object call(Object target, String name, Object... args) throws Exception {
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                m.setAccessible(true);
                return m.invoke(target, args);
            }
        }
        throw new NoSuchMethodException(name);
    }

    private static Object dhRenderingValue() throws Exception {
        Class<?> delayed = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
        Object configs = delayed.getField("configs").get(null);
        if (configs == null) {
            return null;
        }
        return call(call(configs, "graphics"), "renderingEnabled");
    }

    private static void setDhRendering(boolean enable) {
        try {
            Object value = dhRenderingValue();
            if (value == null) {
                return;
            }
            if (!enable) {
                dhPrevious = call(value, "getValue");
                call(value, "setValue", Boolean.FALSE);
                dhDisabled = true;
            } else {
                call(value, "setValue", dhPrevious == null ? Boolean.TRUE : dhPrevious);
                dhDisabled = false;
            }
        } catch (Throwable t) {
            dhFailed = true;
            DoomedTraitsAdditions.LOGGER.warn("Не удалось управлять Distant Horizons (Слепой будет работать только через туман)", t);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || dhFailed || !ModList.get().isLoaded("distanthorizons")) {
            return;
        }
        boolean want = ClientTraits.has(AddTrait.BLIND) && ClientConfig.blindHidesDh();
        if (want && !dhDisabled) {
            setDhRendering(false);
        } else if (!want && dhDisabled) {
            setDhRendering(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (dhDisabled) {
            setDhRendering(true);
        }
        if (shadersOff) {
            setShaders(true);
        }
        if (renderReduced) {
            restoreRenderDistance(Minecraft.getInstance());
        }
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
