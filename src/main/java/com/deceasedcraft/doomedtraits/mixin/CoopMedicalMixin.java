package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.CoopPanels;
import com.deceasedcraft.doomedtraits.server.DoctorView;
import com.deceasedcraft.doomedtraits.server.TreatmentLocks;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.CoopMedical;
import net.mattlives.doomedmatu.body.CoopTreatmentType;
import net.mattlives.doomedmatu.body.TreatmentKind;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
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
            cir.setReturnValue(doomedtraitsadd$treat(player, patient, part));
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
