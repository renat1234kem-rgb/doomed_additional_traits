package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.config.ClientConfig;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.mattlives.doomedmatu.client.ClientProstheticStore;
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
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

/** Слепой: густой туман ограничивает дальность видимости одним чанком (в очках чуть дальше). */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class BlindClient {
    private static final float BASE_FOG_DISTANCE = 16.0F;   // 1 чанк
    private static final float GLASSES_FOG_DISTANCE = 32.0F; // 2 чанка

    // --- Distant Horizons: его дальние участки рисуются мимо ванильного тумана, поэтому на время черты его выключаем ---
    private static boolean dhDisabled;
    private static Object dhPrevious;
    private static boolean dhFailed;

    // --- Oculus / Iris: шейдеры заменяют туман, поэтому на время черты выключаем их через API ---
    private static boolean shadersOff;
    private static boolean shadersPrevious = true;
    private static boolean shadersFailed;

    /** Что мы изменили в настройках игрока и ещё не вернули. Нужен на случай вылета: при следующем входе в мир вернём. */
    private static final Path RESTORE_FILE = FMLPaths.CONFIGDIR.get().resolve("doomed_traits_additions-blind-restore.properties");

    private BlindClient() {
    }

    private static void persist() {
        Properties p = new Properties();
        if (renderReduced) {
            p.setProperty("renderDistance", String.valueOf(renderPrevious));
        }
        if (shadersOff) {
            p.setProperty("shaders", String.valueOf(shadersPrevious));
        }
        if (dhDisabled) {
            p.setProperty("dh", String.valueOf(dhPrevious == null ? Boolean.TRUE : dhPrevious));
        }
        write(p);
    }

    private static void write(Properties p) {
        try {
            if (p.isEmpty()) {
                Files.deleteIfExists(RESTORE_FILE);
                return;
            }
            try (OutputStream out = Files.newOutputStream(RESTORE_FILE)) {
                p.store(out, "Doomed Traits Additions: настройки, временно изменённые чертой Слепой. Файл удаляется после восстановления.");
            }
        } catch (IOException e) {
            DoomedTraitsAdditions.LOGGER.warn("Не удалось записать {}", RESTORE_FILE, e);
        }
    }

    /** Если игра закрылась (вылет) при действующем Слепом, возвращаем настройки при входе в мир. */
    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        if (renderReduced || shadersOff || dhDisabled || !Files.exists(RESTORE_FILE)) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(RESTORE_FILE)) {
            p.load(in);
        } catch (IOException e) {
            return;
        }
        if (p.containsKey("renderDistance")) {
            try {
                Minecraft mc = Minecraft.getInstance();
                mc.options.renderDistance().set(Integer.parseInt(p.getProperty("renderDistance")));
                mc.options.save();
            } catch (NumberFormatException ignored) {
                // повреждённое значение: пропускаем
            }
            p.remove("renderDistance");
        }
        if (p.containsKey("shaders")) {
            try {
                Object api = irisApi();
                if (api != null) {
                    call(call(api, "getConfig"), "setShadersEnabledAndApply", Boolean.parseBoolean(p.getProperty("shaders")));
                }
                p.remove("shaders");
            } catch (Throwable t) {
                DoomedTraitsAdditions.LOGGER.warn("Не удалось вернуть шейдеры после прошлого сеанса", t);
            }
        }
        if (p.containsKey("dh")) {
            try {
                Object value = dhRenderingValue();
                if (value != null) {
                    call(value, "setValue", Boolean.parseBoolean(p.getProperty("dh")));
                    p.remove("dh");
                }
            } catch (Throwable t) {
                DoomedTraitsAdditions.LOGGER.warn("Не удалось вернуть Distant Horizons после прошлого сеанса", t);
            }
        }
        write(p);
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
            persist();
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
            int target = 2; // с шейдерами очки дальность не увеличивают: 2 чанков и так достаточно
            if (!renderReduced) {
                renderPrevious = mc.options.renderDistance().get();
                renderReduced = true;
                persist();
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
        persist();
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
            persist();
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
        // Очки Doomed (safetyglasses) лежат в его собственном слоте «глаза», а не в слоте головы Minecraft
        if (ClientProstheticStore.isWearing(mc.player.getId(), "safetyglasses")) {
            return true;
        }
        // Очки из других модов: предмет на голове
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
