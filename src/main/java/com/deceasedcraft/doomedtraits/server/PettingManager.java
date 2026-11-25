package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CPetStartPacket;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

/**
 * Погладить пушистого друга: ПКМ по нему пустой рукой запускает мини-игру; успех даёт +2 к настроению
 * (не чаще раза в 10 минут). Обидные события друга (обзывания, огрызания) тоже включают эти 10 минут,
 * и пока они идут, друг обижен и гладить себя не даёт.
 */
public final class PettingManager {
    private static final int COOLDOWN_TICKS = 10 * 60 * 20;
    private static final float MOOD_BONUS = 2.0F;
    private static final double MAX_DISTANCE = 4.5;
    private static final double MIN_LOOK_DOT = 0.85;
    private static final int PENDING_TICKS = 30 * 20;

    private static final Map<UUID, Long> BUFF_COOLDOWN_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> OFFENDED_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> PENDING_UNTIL = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_REPLY = new ConcurrentHashMap<>();

    private static final String[] REFUSALS = {
        "Не трогай меня. Я всё ещё злюсь.",
        "Отстань. Сам знаешь, за что.",
        "Руки убери. Потом поговорим.",
        "Нет. Я обижен."
    };
    private static final String[] STILL_PURRING = {
        "Мур... Я ещё не отошёл от прошлого раза.",
        "Подожди немного. Дай побыть в покое.",
        "Хорошо-хорошо, но чуть позже."
    };
    private static final String[] HAPPY = {
        "Мур-р... Ладно, это приятно.",
        "Вот здесь. Ага. Ещё чуть-чуть.",
        "Ты тёплый. Мне нравится.",
        "Мр-р-р. Не останавливайся. Ну, ладно, останавливайся."
    };

    private PettingManager() {
    }

    private static long now(ServerPlayer sp) {
        return sp.server.getTickCount();
    }

    public static void forget(UUID id) {
        BUFF_COOLDOWN_UNTIL.remove(id);
        OFFENDED_UNTIL.remove(id);
        PENDING_UNTIL.remove(id);
        LAST_REPLY.remove(id);
    }

    /** Друг обиделся: на 10 минут бафф от поглаживания недоступен. */
    public static void offend(ServerPlayer sp) {
        long until = now(sp) + COOLDOWN_TICKS;
        OFFENDED_UNTIL.put(sp.getUUID(), until);
        BUFF_COOLDOWN_UNTIL.put(sp.getUUID(), until);
    }

    private static String pick(ServerPlayer sp, String[] arr) {
        return arr[sp.getRandom().nextInt(arr.length)];
    }

    /** Реплика друга, не чаще раза в 5 секунд. */
    private static void reply(ServerPlayer sp, String text) {
        long t = now(sp);
        Long last = LAST_REPLY.get(sp.getUUID());
        if (last != null && t - last < 100) {
            return;
        }
        LAST_REPLY.put(sp.getUUID(), t);
        FriendBridge.say(sp, text, 100);
    }

    public static void tryPet(ServerPlayer sp) {
        DoomedData d = DoomedDataUtil.get(sp).orElse(null);
        if (d == null || !d.isActive() || !sp.isAlive() || d.isDowned() || !sp.getMainHandItem().isEmpty()) {
            return;
        }
        Vec3 friend = FriendBridge.scenePosition(sp);
        if (friend == null) {
            return;
        }
        Vec3 head = friend.add(0.0, 0.9, 0.0);
        Vec3 to = head.subtract(sp.getEyePosition());
        if (to.length() > MAX_DISTANCE || sp.getLookAngle().dot(to.normalize()) < MIN_LOOK_DOT) {
            return;
        }
        long t = now(sp);
        UUID id = sp.getUUID();
        if (OFFENDED_UNTIL.getOrDefault(id, 0L) > t) {
            reply(sp, pick(sp, REFUSALS));
            return;
        }
        if (BUFF_COOLDOWN_UNTIL.getOrDefault(id, 0L) > t) {
            reply(sp, pick(sp, STILL_PURRING));
            return;
        }
        PENDING_UNTIL.put(id, t + PENDING_TICKS);
        ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new S2CPetStartPacket());
    }

    public static void result(ServerPlayer sp, boolean success) {
        UUID id = sp.getUUID();
        Long until = PENDING_UNTIL.remove(id);
        if (!success || until == null || until < now(sp)) {
            return;
        }
        DoomedDataUtil.get(sp).ifPresent(d -> d.addHappiness(MOOD_BONUS));
        BUFF_COOLDOWN_UNTIL.put(id, now(sp) + COOLDOWN_TICKS);
        FriendBridge.say(sp, pick(sp, HAPPY), 120);
    }
}
