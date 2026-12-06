package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CPetStartPacket;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

/**
 * Погладить пушистого друга: ПКМ по нему пустой рукой запускает мини-игру; успех даёт +2 к настроению
 * (не чаще раза в 5 минут). Обидные события друга (обзывания, огрызания, удар по нему) тоже включают эти 5 минут,
 * и пока они идут, друг обижен и гладить себя не даёт.
 */
public final class PettingManager {
    private static final int COOLDOWN_TICKS = 5 * 60 * 20;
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

    /** Друг обиделся: на 5 минут бафф от поглаживания недоступен. */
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

    private static final String[] HIT_LINES = {
        "Ай! За что?!",
        "Ты чего?! Больно же!",
        "Вот так, значит... Ну, ладно.",
        "Я тебе доверял."
    };
    private static final String[] SHOT_LINES = {
        "Ты в меня стрелял?! Серьёзно?!",
        "Мимо, но осадочек остался.",
        "Это было совсем не смешно.",
        "Я всё запомнил."
    };
    private static final double HIT_DISTANCE = 3.5;

    /** Друга ударили (ЛКМ в воздух рядом с ним) или в него попали снарядом: он исчезает, обижается, настроение падает. */
    private static void scareAway(ServerPlayer sp, String[] lines) {
        UUID id = sp.getUUID();
        FriendBridge.dismiss(sp);
        FriendBridge.say(sp, pick(sp, lines), 100, false);
        offend(sp);
        PENDING_UNTIL.remove(id);
        DoomedDataUtil.get(sp).ifPresent(d -> d.addHappiness(-1.0F));
    }

    public static void hitFriend(ServerPlayer sp) {
        DoomedData d = DoomedDataUtil.get(sp).orElse(null);
        if (d == null || !d.isActive() || !sp.isAlive()) {
            return;
        }
        Vec3 friend = FriendBridge.scenePosition(sp);
        if (friend == null) {
            return;
        }
        Vec3 to = friend.add(0.0, 0.9, 0.0).subtract(sp.getEyePosition());
        if (to.length() > HIT_DISTANCE || sp.getLookAngle().dot(to.normalize()) < MIN_LOOK_DOT) {
            return;
        }
        scareAway(sp, HIT_LINES);
    }

    /** Каждые 2 тика: снаряд игрока (стрела, пуля) в теле друга. */
    public static void projectileTick(ServerPlayer sp) {
        if (sp.tickCount % 2 != 0) {
            return;
        }
        Vec3 friend = FriendBridge.scenePosition(sp);
        if (friend == null) {
            return;
        }
        AABB box = new AABB(friend.x - 0.7, friend.y, friend.z - 0.7, friend.x + 0.7, friend.y + 1.9, friend.z + 0.7);
        boolean hit = !sp.level().getEntitiesOfClass(Projectile.class, box, p -> p.getOwner() == sp).isEmpty();
        if (hit) {
            scareAway(sp, SHOT_LINES);
        }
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
