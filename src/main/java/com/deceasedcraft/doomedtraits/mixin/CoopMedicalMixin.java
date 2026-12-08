package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.DoctorView;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.CoopMedical;
import net.mattlives.doomedmatu.body.CoopTreatmentType;
import net.mattlives.doomedmatu.body.TreatmentKind;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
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

    @Inject(method = "beginSelfTreatment", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$treatPatient(
        ServerPlayer player, CoopTreatmentType type, BodyPart part, boolean force, CallbackInfoReturnable<Boolean> cir
    ) {
        ServerPlayer patient = DoctorView.patientOf(player);
        if (patient != null) {
            cir.setReturnValue(doomedtraitsadd$treat(player, patient, part));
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
        }
    }

    @Inject(method = "resolvePatient", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$resolve(ServerPlayer healer, int patientId, CallbackInfoReturnable<ServerPlayer> cir) {
        ServerPlayer patient = DoctorView.patientOf(healer);
        if (patient != null && (patientId < 0 || patientId == healer.getId())) {
            cir.setReturnValue(patient);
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
