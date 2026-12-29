package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.config.CommonConfig;
import com.deceasedcraft.doomedtraits.net.ModNet;
import com.deceasedcraft.doomedtraits.net.S2CCoopPacket;
import com.deceasedcraft.doomedtraits.net.S2CDoctorViewPacket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.ConsentGate;
import net.mattlives.doomedmatu.body.CoopTreatmentType;
import net.mattlives.doomedmatu.body.CprService;
import net.mattlives.doomedmatu.body.DrugType;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.network.DoomedNetwork;
import net.mattlives.doomedmatu.item.AntibioticItem;
import net.mattlives.doomedmatu.item.BraingrowItem;
import net.mattlives.doomedmatu.item.DrinkItem;
import net.mattlives.doomedmatu.item.MedDrinkItem;
import net.mattlives.doomedmatu.item.MindwipeItem;
import net.mattlives.doomedmatu.item.RevivolItem;
import net.mattlives.doomedmatu.item.SuppressantItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.network.PacketDistributor;

/**
 * Режим «Доктор смотрит пациента»: клиент доктора открывает обычную панель здоровья Doomed, но с данными пациента.
 * Данные пациента приходят отдельно (между маркерами PATIENT_BEGIN / PATIENT_END) и не подменяют данные самого доктора:
 * его собственные эффекты (дрожь руки, потеря сознания, пульс) считаются по нему, а не по пациенту.
 * Режим живёт, пока доктор рядом и не закрыл панель; экраны лечения (мини-игры) поверх панели его не прерывают.
 */
public final class DoctorView {
    /** Выставляется, пока мы сами отправляем доктору данные пациента, чтобы не зациклиться. */
    public static final ThreadLocal<Boolean> REENTRY = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final double MAX_DISTANCE_SQ = 12.0 * 12.0;
    private static final double TREAT_DISTANCE_SQ = 6.0 * 6.0;
    private static final long MAX_TICKS = 10 * 60 * 20L;
    /** Как часто освежать панель, если данные пациента менялись «сами» (кровотечение и т. п.). */
    private static final int REFRESH_TICKS = 5;

    private record View(UUID patient, long startTick) {
    }

    private static final Map<UUID, View> VIEWS = new ConcurrentHashMap<>();
    /** Тик последней отправки данных пациента каждому доктору (чтобы частые синхронизации не заваливали канал). */
    private static final Map<UUID, Long> LAST_PUSH = new ConcurrentHashMap<>();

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

    /** Доктора, которые сейчас смотрят этого пациента. */
    public static List<ServerPlayer> doctorsOf(ServerPlayer patient) {
        List<ServerPlayer> out = new ArrayList<>();
        for (Map.Entry<UUID, View> e : VIEWS.entrySet()) {
            if (e.getValue().patient().equals(patient.getUUID())) {
                ServerPlayer d = patient.server.getPlayerList().getPlayer(e.getKey());
                if (d != null) {
                    out.add(d);
                }
            }
        }
        return out;
    }

    /** Лечит ли healer именно этого пациента из его панели. */
    public static boolean treats(ServerPlayer healer, ServerPlayer patient) {
        return patient != null && patient == patientOf(healer);
    }

    /** Нужно ли обойти запрос согласия у пациента. */
    public static boolean skipsConsent(ServerPlayer healer, ServerPlayer patient) {
        return CommonConfig.doctorSkipsConsent() && treats(healer, patient);
    }

    public static boolean begin(ServerPlayer doctor, ServerPlayer patient) {
        if (DoomedDataUtil.get(patient).map(pd -> !pd.isActive()).orElse(true)) {
            return false; // лечить нечего: у пациента не включён режим Doomed
        }
        VIEWS.put(doctor.getUUID(), new View(patient.getUUID(), doctor.server.getTickCount()));
        pushPatient(doctor, patient); // данные должны прийти раньше, чем откроется панель
        ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> doctor), new S2CDoctorViewPacket(true, patient.getGameProfile().getName()));
        CoopPanels.pushBusy(patient);
        return true;
    }

    public static void end(ServerPlayer doctor, boolean tellClient) {
        ServerPlayer patient = patientOf(doctor);
        if (VIEWS.remove(doctor.getUUID()) == null) {
            return;
        }
        if (patient != null) {
            CoopPanels.cursorsGone(doctor, patient);
        }
        if (tellClient) {
            ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> doctor), new S2CDoctorViewPacket(false, ""));
        }
    }

    public static void forget(UUID doctor) {
        VIEWS.remove(doctor);
        LAST_PUSH.remove(doctor);
    }

    /** Отправляет доктору текущие данные пациента (клиент держит их отдельно от данных самого доктора). */
    private static void pushPatient(ServerPlayer doctor, ServerPlayer patient) {
        DoomedData pd = DoomedDataUtil.get(patient).orElse(null);
        if (pd == null) {
            return;
        }
        LAST_PUSH.put(doctor.getUUID(), (long) doctor.server.getTickCount());
        ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> doctor), S2CCoopPacket.patientBegin(patient.getId()));
        REENTRY.set(Boolean.TRUE);
        try {
            DoomedNetwork.syncTo(doctor, pd);
        } finally {
            REENTRY.set(Boolean.FALSE);
        }
        // Раны и визуальные данные пациента приходят под его собственным id, а не под id доктора
        DoomedNetwork.sendExtractionWoundSnapshot(doctor, patient, pd);
        DoomedNetwork.sendProstheticVisualTo(doctor, patient, pd);
        ModNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> doctor), S2CCoopPacket.marker(S2CCoopPacket.Kind.PATIENT_END));
    }

    /** Doomed только что синхронизировал пациента (после любого лечения): сразу обновляем панель у его докторов. */
    public static void onPatientSynced(ServerPlayer patient) {
        if (VIEWS.isEmpty() || REENTRY.get()) {
            return;
        }
        long now = patient.server.getTickCount();
        for (ServerPlayer doctor : doctorsOf(patient)) {
            if (now - LAST_PUSH.getOrDefault(doctor.getUUID(), -10L) >= 2L) {
                pushPatient(doctor, patient);
            }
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
        pushPatient(doctor, patient);
    }

    // ---------- кнопки панели доктора ----------

    private static ServerPlayer reachablePatient(ServerPlayer doctor) {
        ServerPlayer patient = patientOf(doctor);
        if (patient == null) {
            return null;
        }
        if (doctor.distanceToSqr(patient) > TREAT_DISTANCE_SQ) {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.too_far"), true);
            return null;
        }
        return patient;
    }

    /** Кнопка «Снаряжение»: экстренное снаряжение пациента (автопомпа, акваланг и т. п.). */
    public static void openEquipment(ServerPlayer doctor) {
        ServerPlayer patient = reachablePatient(doctor);
        if (patient == null) {
            return;
        }
        if (CommonConfig.doctorSkipsConsent()) {
            DoomedBridge.openEquipment(doctor, patient, false);
        } else {
            ConsentGate.requestEquipment(doctor, patient);
        }
    }

    /** Кнопка «Дать»: предмет из руки доктора (таблетка, еда, питьё) пациенту, который без сознания. */
    public static void feed(ServerPlayer doctor) {
        ServerPlayer patient = reachablePatient(doctor);
        if (patient == null) {
            return;
        }
        if (!ConsentGate.cannotAnswer(patient)) {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.feed.awake"), true);
            return;
        }
        ItemStack stack = doctor.getMainHandItem();
        UseAnim anim = stack.getUseAnimation();
        Item item = stack.getItem();
        boolean giveable = !stack.isEmpty() && (stack.isEdible() || anim == UseAnim.EAT || anim == UseAnim.DRINK
            || item instanceof AntibioticItem || item instanceof BraingrowItem || item instanceof MindwipeItem
            || item instanceof SuppressantItem || item instanceof RevivolItem || item instanceof MedDrinkItem || item instanceof DrinkItem);
        if (!giveable) {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.feed.item"), true);
            return;
        }
        int before = stack.getCount();
        ItemStack used = stack.copy();
        String name = stack.getHoverName().getString();
        ItemStack result = stack.finishUsingItem(patient.level(), patient);
        if (result == stack && stack.getCount() == before) {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.feed.fail"), true);
            return;
        }
        if (result != stack) { // осталась тара (бутылка и т. п.)
            if (stack.isEmpty()) {
                doctor.setItemInHand(InteractionHand.MAIN_HAND, result);
            } else if (!doctor.getInventory().add(result)) {
                doctor.drop(result, false);
            }
        }
        // finishUsingItem не вызывает событие Forge: лактозу и вегетарианство проверяем сами
        AdditionalTraitEvents.foodReaction(patient, used);
        DoomedDataUtil.sync(patient);
        DoomedNetwork.sendCoopNotice(patient, doctor.getGameProfile().getName(), name);
    }

    /** Кнопка «СЛР»: сердечно-лёгочная реанимация. Как и в Doomed, нужна остановка сердца и две свободные руки. */
    public static void startCpr(ServerPlayer doctor) {
        ServerPlayer patient = reachablePatient(doctor);
        DoomedData pd = patient == null ? null : DoomedDataUtil.get(patient).orElse(null);
        if (pd == null || !pd.isActive()) {
            return;
        }
        if (!pd.isInCardiacArrest()) {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.cpr.no"), true);
            return;
        }
        if (!doctor.getMainHandItem().isEmpty() || !doctor.getOffhandItem().isEmpty()) {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.cpr.hands"), true);
            return;
        }
        String busy = TreatmentLocks.acquire(doctor, patient, BodyPart.THORAX);
        if (busy != null) {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.busy", busy), true);
            return;
        }
        CoopPanels.pushBusy(patient);
        if (CprService.begin(doctor, patient, pd) && DoomedBridge.openMinigame(doctor, patient, pd, CoopTreatmentType.CPR, BodyPart.THORAX, DrugType.OPIUM)) {
            DoomedNetwork.sendCoopNotice(patient, doctor.getGameProfile().getName(), "chest compressions");
        } else {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.cpr.fail"), true);
        }
    }
}
