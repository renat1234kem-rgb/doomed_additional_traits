package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.mattlives.doomedmatu.network.DoomedNetwork;
import net.mattlives.doomedmatu.network.S2CImaginaryFriendLinePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * Мост к «пушистому другу» Doomed. Его классы пакетные (package-private), поэтому через рефлексию.
 * Если что-то изменится в новой версии Doomed - просто вернёт false и событие заменится сообщением.
 */
public final class FriendBridge {
    public static final String WAITER_ID = "doomedmatu:the_one_who_waits";
    private static final String BODY = "net.mattlives.doomedmatu.body.";
    private static boolean warned;

    private FriendBridge() {
    }

    private static Class<?> cls(ServerPlayer sp, String name) throws ClassNotFoundException {
        return Class.forName(BODY + name, false, sp.getClass().getClassLoader());
    }

    private static Object call(Object target, String method) throws Exception {
        Method m = target.getClass().getDeclaredMethod(method);
        m.setAccessible(true);
        return m.invoke(target);
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, Object> states(ServerPlayer sp) throws Exception {
        Field f = cls(sp, "ImaginaryFriend").getDeclaredField("states");
        f.setAccessible(true);
        return (Map<UUID, Object>) f.get(null);
    }

    @SuppressWarnings("unchecked")
    private static Map<ResourceLocation, Object> friends(ServerPlayer sp) throws Exception {
        Field f = cls(sp, "ImaginaryFriend").getDeclaredField("friends");
        f.setAccessible(true);
        return (Map<ResourceLocation, Object>) f.get(null);
    }

    private static Field friendField(Object state) throws Exception {
        Field f = state.getClass().getDeclaredField("friend");
        f.setAccessible(true);
        return f;
    }

    /** Реплика текущего друга игрока. */
    public static boolean say(ServerPlayer sp, String text, int durationTicks) {
        try {
            Object state = states(sp).get(sp.getUUID());
            if (state == null) {
                return false;
            }
            ResourceLocation id = ResourceLocation.tryParse((String) friendField(state).get(state));
            Object def = id == null ? null : friends(sp).get(id);
            return def != null && send(sp, def, text, durationTicks);
        } catch (Throwable t) {
            warn(t);
            return false;
        }
    }

    /**
     * Друг на одну реплику превращается в «Того, кто ждёт»; возвращает прежний id друга (или null).
     * Вернуть обратно нужно через restore().
     */
    public static String swapToWaiter(ServerPlayer sp, int durationTicks) {
        try {
            Object state = states(sp).get(sp.getUUID());
            ResourceLocation waiter = ResourceLocation.tryParse(WAITER_ID);
            Object def = waiter == null ? null : friends(sp).get(waiter);
            if (state == null || def == null) {
                return null;
            }
            Field f = friendField(state);
            String previous = (String) f.get(state);
            String text = randomLine(sp, def);
            if (text == null) {
                return null;
            }
            f.set(state, WAITER_ID);
            send(sp, def, text, durationTicks);
            return previous;
        } catch (Throwable t) {
            warn(t);
            return null;
        }
    }

    public static void restore(ServerPlayer sp, String previousId) {
        try {
            Object state = states(sp).get(sp.getUUID());
            if (state != null && previousId != null) {
                Field f = friendField(state);
                f.set(state, previousId);
            }
        } catch (Throwable t) {
            warn(t);
        }
    }

    @SuppressWarnings("unchecked")
    private static String randomLine(ServerPlayer sp, Object def) throws Exception {
        Map<Object, List<Object>> lines = (Map<Object, List<Object>>) call(def, "lines");
        List<String> texts = new ArrayList<>();
        for (List<Object> list : lines.values()) {
            for (Object line : list) {
                Object t = call(line, "text");
                if (t instanceof String s && !s.isBlank()) {
                    texts.add(s);
                }
            }
        }
        return texts.isEmpty() ? null : texts.get(sp.getRandom().nextInt(texts.size()));
    }

    private static boolean send(ServerPlayer sp, Object def, String text, int durationTicks) throws Exception {
        ResourceLocation id = (ResourceLocation) call(def, "id");
        String name = (String) call(def, "name");
        DoomedNetwork.CHANNEL.send(
            PacketDistributor.PLAYER.with(() -> sp),
            new S2CImaginaryFriendLinePacket(id, name, "dta_" + System.nanoTime(), text, null, durationTicks)
        );
        Object appearance = call(def, "appearance");
        Method show = cls(sp, "ImaginaryFriendApparitions").getDeclaredMethod(
            "show", ServerPlayer.class, appearance.getClass(), int.class
        );
        show.setAccessible(true);
        show.invoke(null, sp, appearance, durationTicks);
        return true;
    }

    private static void warn(Throwable t) {
        if (!warned) {
            warned = true;
            DoomedTraitsAdditions.LOGGER.warn("FriendBridge: не удалось обратиться к «пушистому другу» Doomed", t);
        }
    }
}
