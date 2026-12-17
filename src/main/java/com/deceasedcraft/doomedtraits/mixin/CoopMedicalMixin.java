package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.CoopPanels;
import com.deceasedcraft.doomedtraits.server.DoctorView;
import com.deceasedcraft.doomedtraits.server.DoomedBridge;
import com.deceasedcraft.doomedtraits.server.TreatmentLocks;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.CoopMedical;
import net.mattlives.doomedmatu.body.CoopTreatmentType;
import net.mattlives.doomedmatu.body.DrugType;
import net.mattlives.doomedmatu.body.LimbData;
import net.mattlives.doomedmatu.body.TreatmentKind;
import net.mattlives.doomedmatu.body.TreatmentService;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.network.DoomedNetwork;
import net.mattlives.doomedmatu.registry.DoomedItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Лечение из панели пациента: пока доктор смотрит пациента, «себя» (id -1) означает пациента,
 * а все действия панели (лечение, укол, протез) применяются к пациенту, а не к самому доктору.
 */
@Mixin(value = CoopMedical.class, remap = false)
public abstract class CoopMedicalMixin {

    /** Закрытый метод Doomed: «применить предмет из руки к части тела пациента» (то же, что ПКМ предметом по игроку). */
    @Shadow(remap = false)
    private static boolean startTreatment(ServerPlayer healer, ServerPlayer patient, DoomedData pd, ItemStack held, BodyPart aimed) {
        throw new AssertionError();
    }

    /** Действие из панели доктора: давление и извлечение стрел/осколков руками (Doomed умеет это только для себя), остальное предметом из руки. */
    private static boolean doomedtraitsadd$treatType(ServerPlayer doctor, ServerPlayer patient, CoopTreatmentType type, BodyPart part) {
        DoomedData pd = DoomedDataUtil.get(patient).orElse(null);
        if (pd == null || !pd.isActive()) {
            return false;
        }
        boolean extract = type == CoopTreatmentType.EXTRACT_ARROW || type == CoopTreatmentType.REMOVE_SHRAPNEL;
        if (type != CoopTreatmentType.PRESSURE && !(extract && !doctor.getMainHandItem().is(DoomedItems.TWEEZERS.get()))) {
            return startTreatment(doctor, patient, pd, doctor.getMainHandItem(), part);
        }
        if (doomedtraitsadd$busy(doctor, patient, part)) {
            return true;
        }
        LimbData limb = pd.getLimb(part);
        if (type == CoopTreatmentType.PRESSURE) {
            if (limb.getBleed() <= 0.0F) {
                return true;
            }
            if (!doctor.getMainHandItem().isEmpty() || !doctor.getOffhandItem().isEmpty()) {
                doctor.displayClientMessage(Component.translatable("doomed_traits_additions.hands"), true);
                return true;
            }
            DoomedBridge.openMinigame(doctor, patient, pd, type, part, DrugType.OPIUM);
            DoomedNetwork.sendCoopNotice(patient, doctor.getGameProfile().getName(), "direct pressure");
            return true;
        }
        boolean arrow = type == CoopTreatmentType.EXTRACT_ARROW;
        if (arrow ? !limb.hasArrow() : limb.getShrapnel() <= 0) {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.nothing_to_extract"), true);
            return true;
        }
        if (!arrow && !TreatmentService.canRemoveShrapnelAtPain(limb.getPain())) {
            doctor.displayClientMessage(Component.translatable("doomed_traits_additions.too_painful"), true);
            return true;
        }
        DoomedBridge.openMinigame(doctor, patient, pd, type, part, DrugType.OPIUM);
        return true;
    }

    /** Применить предмет из главной руки доктора к части тела его пациента. */
    private static boolean doomedtraitsadd$treat(ServerPlayer doctor, ServerPlayer patient, BodyPart part) {
        DoomedData pd = DoomedDataUtil.get(patient).orElse(null);
        return pd != null && pd.isActive() && startTreatment(doctor, patient, pd, doctor.getMainHandItem(), part);
    }

    /**
     * Эту часть тела уже лечит другой игрок? Тогда не даём начать (и сообщаем кто). Иначе занимаем её за healer-ом.
     * Работает для любого лечения другого игрока и для самолечения из панели.
     */
    private static boolean doomedtraitsadd$busy(ServerPlayer healer, ServerPlayer patient, BodyPart part) {
        String who = TreatmentLocks.acquire(healer, patient, part);
        if (who != null) {
            healer.displayClientMessage(Component.translatable("doomed_traits_additions.busy", who), true);
            return true;
        }
        if (part != null) {
            CoopPanels.pushBusy(patient);
        }
        return false;
    }

    /** Лечение предметом из руки (в том числе из панели доктора) начинается только если часть тела свободна. */
    @Inject(method = "startTreatment", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$lockStart(
        ServerPlayer healer, ServerPlayer patient, DoomedData pd, ItemStack held, BodyPart aimed, CallbackInfoReturnable<Boolean> cir
    ) {
        if (doomedtraitsadd$busy(healer, patient, aimed)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "beginSelfTreatment", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$treatPatient(
        ServerPlayer player, CoopTreatmentType type, BodyPart part, boolean force, CallbackInfoReturnable<Boolean> cir
    ) {
        ServerPlayer patient = DoctorView.patientOf(player);
        if (patient != null) {
            cir.setReturnValue(doomedtraitsadd$treatType(player, patient, type, part));
        } else if (doomedtraitsadd$busy(player, player, part)) {
            cir.setReturnValue(true);
        }
    }

    /** Кнопка «укол» в панели: без этого доктор кололся бы сам. */
    @Inject(
        method = "beginSelfInjection(Lnet/minecraft/server/level/ServerPlayer;Lnet/mattlives/doomedmatu/body/BodyPart;Z)V",
        at = @At("HEAD"), cancellable = true, remap = false
    )
    private static void doomedtraitsadd$injectPatient(ServerPlayer player, BodyPart part, boolean force, CallbackInfo ci) {
        ServerPlayer patient = DoctorView.patientOf(player);
        if (patient != null) {
            doomedtraitsadd$treat(player, patient, part);
            ci.cancel();
        } else if (doomedtraitsadd$busy(player, player, part)) {
            ci.cancel();
        }
    }

    /** Кнопка «протез» в панели. */
    @Inject(
        method = "beginSelfProsthetic(Lnet/minecraft/server/level/ServerPlayer;Lnet/mattlives/doomedmatu/body/BodyPart;Z)Z",
        at = @At("HEAD"), cancellable = true, remap = false
    )
    private static void doomedtraitsadd$prostheticPatient(ServerPlayer player, BodyPart part, boolean force, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer patient = DoctorView.patientOf(player);
        if (patient != null) {
            cir.setReturnValue(doomedtraitsadd$treat(player, patient, part));
        } else if (doomedtraitsadd$busy(player, player, part)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "resolvePatient", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$resolve(ServerPlayer healer, int patientId, CallbackInfoReturnable<ServerPlayer> cir) {
        ServerPlayer patient = DoctorView.patientOf(healer);
        if (patient != null && (patientId < 0 || patientId == healer.getId())) {
            TreatmentLocks.touch(healer, patient);
            cir.setReturnValue(patient);
        }
    }

    /** Любое действие лечения идёт через resolvePatient: пока оно продолжается, часть тела остаётся занятой. */
    @Inject(method = "resolvePatient", at = @At("RETURN"), remap = false)
    private static void doomedtraitsadd$keepLock(ServerPlayer healer, int patientId, CallbackInfoReturnable<ServerPlayer> cir) {
        ServerPlayer patient = cir.getReturnValue();
        if (patient != null) {
            TreatmentLocks.touch(healer, patient);
        }
    }

    /**
     * Doomed сам проверяет каждый шаг лечения (разрешение, токен, повторы в тот же тик). Мы вмешиваемся только
     * тогда, когда он отказал, а лечит доктор из панели своего пациента: тогда шаг засчитывается.
     * Шины идут отдельной процедурой и сюда не попадают.
     */
    @Inject(
        method = "authorizeTreatmentCommit(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ServerPlayer;Lnet/mattlives/doomedmatu/body/BodyPart;Lnet/mattlives/doomedmatu/body/TreatmentKind;FJIJ)Lnet/mattlives/doomedmatu/body/CoopMedical$TreatmentCommitAuthorization;",
        at = @At("RETURN"), cancellable = true, remap = false
    )
    private static void doomedtraitsadd$authorize(
        ServerPlayer healer, ServerPlayer patient, BodyPart part, TreatmentKind kind, float amount, long token, int seq, long wound,
        CallbackInfoReturnable<CoopMedical.TreatmentCommitAuthorization> cir
    ) {
        if (cir.getReturnValue() == CoopMedical.TreatmentCommitAuthorization.REJECT && kind != TreatmentKind.SPLINT
            && DoctorView.treats(healer, patient)) {
            cir.setReturnValue(CoopMedical.TreatmentCommitAuthorization.APPLY);
        }
    }
}
