package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.DoctorView;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.CoopMedical;
import net.mattlives.doomedmatu.body.TreatmentKind;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Лечение из панели пациента: «себя» (id -1) для доктора на это время означает пациента,
 * и применение лечения не требует отдельного разрешения.
 */
@Mixin(value = CoopMedical.class, remap = false)
public abstract class CoopMedicalMixin {

    @Inject(method = "resolvePatient", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$resolve(ServerPlayer healer, int patientId, CallbackInfoReturnable<ServerPlayer> cir) {
        ServerPlayer patient = DoctorView.patientOf(healer);
        if (patient != null && (patientId < 0 || patientId == healer.getId())) {
            cir.setReturnValue(patient);
        }
    }

    @Inject(
        method = "authorizeTreatmentCommit(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ServerPlayer;Lnet/mattlives/doomedmatu/body/BodyPart;Lnet/mattlives/doomedmatu/body/TreatmentKind;FJIJ)Lnet/mattlives/doomedmatu/body/CoopMedical$TreatmentCommitAuthorization;",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private static void doomedtraitsadd$authorize(
        ServerPlayer healer, ServerPlayer patient, BodyPart part, TreatmentKind kind, float amount, long token, int seq, long wound,
        CallbackInfoReturnable<CoopMedical.TreatmentCommitAuthorization> cir
    ) {
        if (patient != null && patient == DoctorView.patientOf(healer)) {
            cir.setReturnValue(CoopMedical.TreatmentCommitAuthorization.APPLY);
        }
    }

    @Inject(
        method = "authorizeTreatmentCommit(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ServerPlayer;Lnet/mattlives/doomedmatu/body/BodyPart;Lnet/mattlives/doomedmatu/body/TreatmentKind;FJI)Lnet/mattlives/doomedmatu/body/CoopMedical$TreatmentCommitAuthorization;",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private static void doomedtraitsadd$authorizeShort(
        ServerPlayer healer, ServerPlayer patient, BodyPart part, TreatmentKind kind, float amount, long token, int seq,
        CallbackInfoReturnable<CoopMedical.TreatmentCommitAuthorization> cir
    ) {
        if (patient != null && patient == DoctorView.patientOf(healer)) {
            cir.setReturnValue(CoopMedical.TreatmentCommitAuthorization.APPLY);
        }
    }
}
