package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.DoctorView;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.CoopMedical;
import net.mattlives.doomedmatu.body.CoopTreatmentType;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Shadow;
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

    /** Закрытый метод Doomed: «применить предмет из руки к части тела пациента» (то же, что ПКМ предметом по игроку). */
    @Shadow(remap = false)
    private static boolean startTreatment(ServerPlayer healer, ServerPlayer patient, DoomedData pd, ItemStack held, BodyPart aimed) {
        throw new AssertionError();
    }

    /**
     * Клик по части тела в панели пациента: вместо лечения себя применяем предмет из главной руки доктора
     * к выбранной части тела пациента (по правилам Doomed: нужный предмет в руке, согласие, мини-игра).
     */
    @Inject(method = "beginSelfTreatment", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$treatPatient(
        ServerPlayer player, CoopTreatmentType type, BodyPart part, boolean force, CallbackInfoReturnable<Boolean> cir
    ) {
        ServerPlayer patient = DoctorView.patientOf(player);
        if (patient == null) {
            return;
        }
        DoomedData pd = DoomedDataUtil.get(patient).orElse(null);
        if (pd == null || !pd.isActive()) {
            cir.setReturnValue(false);
            return;
        }
        cir.setReturnValue(startTreatment(player, patient, pd, player.getMainHandItem(), part));
    }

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
