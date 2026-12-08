package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.config.CommonConfig;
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
 * Режим живёт, пока доктор рядом и не закрыл панель; экраны лечения (мини-игры) поверх панели его не прерывают.
 */
public final class DoctorView {
    /** Выставляется, пока мы сами отправляем доктору данные пациента, чтобы не зациклиться. */
    public static final ThreadLocal<Boolean> REENTRY = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final ThreadLocal<Boolean> PUSHING = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final double MAX_DISTANCE_SQ = 12.0 * 12.0;
    private static final long MAX_TICKS = 10 * 60 * 20L;
    /** Как часто освежать панель, если данные пациента менялись «сами» (кровотечение и т. п.). */
    private static final int REFRESH_TICKS = 5;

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

    /** Лечит ли healer именно этого пациента из его панели. */
    public static boolean treats(ServerPlayer healer, ServerPlayer patient) {
        return patient != null && patient == patientOf(healer);
    }

    /** Нужно ли обойти запрос согласия у пациента. */
    public static boolean skipsConsent(ServerPlayer healer, ServerPlayer patient) {
        return CommonConfig.doctorSkipsConsent() && treats(healer, patient);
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

    /** Doomed только что синхронизировал пациента (после любого лечения): сразу обновляем панель у его докторов. */
    public static void onPatientSynced(ServerPlayer patient) {
        if (VIEWS.isEmpty() || REENTRY.get() || PUSHING.get()) {
            return;
        }
        PUSHING.set(Boolean.TRUE);
        try {
            for (Map.Entry<UUID, View> e : VIEWS.entrySet()) {
                if (e.getValue().patient().equals(patient.getUUID())) {
                    ServerPlayer doctor = patient.server.getPlayerList().getPlayer(e.getKey());
                    if (doctor != null) {
                        DoomedDataUtil.sync(doctor);
                    }
                }
            }
        } finally {
            PUSHING.set(Boolean.FALSE);
        }
    }

    /** Освежаем панель и проверяем условия (расстояние, жив ли пациент, время, черта). */
    public static void tick(ServerPlayer doctor, DoomedData d) {
        View v = VIEWS.get(doctor.getUUID());
        if (v == null || doctor.tickCount % REFRESH_TICKS != 0) {
            return;
        }
        ServerPlayer patient = patientOf(doctor);
        if (patient == null || !doctor.isAlive() || !AddTraits.active(d, AddTrait.DOCTOR)
            || patient.level() != doctor.level() || doctor.distanceToSqr(patient) > MAX_DISTANCE_SQ
            || doctor.server.getTickCount() - v.startTick() > MAX_TICKS) {
            end(doctor, true);
            return;
        }
        DoomedDataUtil.sync(doctor);
    }
}
