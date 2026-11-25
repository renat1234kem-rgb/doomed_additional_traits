package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CDoctorViewPacket;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * Режим «Доктор смотрит пациента»: пока он активен, Doomed присылает доктору (вместо его собственных данных)
 * данные пациента, а клиент открывает обычную панель здоровья Doomed. Свои данные доктора на сервере не меняются.
 */
public final class DoctorView {
    /** Выставляется, пока мы сами вызываем синхронизацию, чтобы не зациклиться. */
    public static final ThreadLocal<Boolean> REENTRY = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final double MAX_DISTANCE_SQ = 12.0 * 12.0;
    private static final long MAX_TICKS = 10 * 60 * 20L;

    private record View(UUID patient, long startTick) {
    }

    private static final Map<UUID, View> VIEWS = new ConcurrentHashMap<>();

    private DoctorView() {
    }

    public static ServerPlayer patientOf(ServerPlayer doctor) {
        View v = VIEWS.get(doctor.getUUID());
        if (v == null) {
            return null;
        }
        ServerPlayer p = doctor.server.getPlayerList().getPlayer(v.patient());
        return p != null && p.isAlive() ? p : null;
    }

    public static void begin(ServerPlayer doctor, ServerPlayer patient) {
        VIEWS.put(doctor.getUUID(), new View(patient.getUUID(), doctor.server.getTickCount()));
        ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> doctor), new S2CDoctorViewPacket(true, patient.getGameProfile().getName()));
        DoomedDataUtil.sync(doctor);
    }

    public static void end(ServerPlayer doctor, boolean tellClient) {
        if (VIEWS.remove(doctor.getUUID()) == null) {
            return;
        }
        if (tellClient) {
            ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> doctor), new S2CDoctorViewPacket(false, ""));
        }
        DoomedDataUtil.sync(doctor); // вернуть клиенту доктора его собственные данные
    }

    public static void forget(UUID doctor) {
        VIEWS.remove(doctor);
    }

    /** Каждые 10 тиков: освежаем панель, проверяем условия (расстояние, жив ли пациент, время, черта). */
    public static void tick(ServerPlayer doctor, DoomedData d) {
        View v = VIEWS.get(doctor.getUUID());
        if (v == null || doctor.tickCount % 10 != 0) {
            return;
        }
        ServerPlayer patient = patientOf(doctor);
        long now = doctor.server.getTickCount();
        if (patient == null || !doctor.isAlive() || !AddTraits.active(d, AddTrait.DOCTOR)
            || patient.level() != doctor.level() || doctor.distanceToSqr(patient) > MAX_DISTANCE_SQ
            || now - v.startTick() > MAX_TICKS) {
            end(doctor, true);
            return;
        }
        DoomedDataUtil.sync(doctor);
    }
}
