package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.client.HallucinationClient;
import com.deceasedcraft.doomedtraits.client.PatientSwap;
import net.mattlives.doomedmatu.client.ClientDoomedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Приём данных пациента доктором и лже-показатели во время галлюцинации (только клиент). */
@Mixin(value = ClientDoomedData.class, remap = false)
public abstract class ClientDoomedDataMixin {
    @Inject(method = {"apply", "applyBodyProfile"}, at = @At("HEAD"), remap = false)
    private static void doomedtraitsadd$patientStart(CallbackInfo ci) {
        PatientSwap.beforeApply();
    }

    @Inject(method = {"apply", "applyBodyProfile"}, at = @At("RETURN"), remap = false)
    private static void doomedtraitsadd$patientEnd(CallbackInfo ci) {
        PatientSwap.afterApply();
    }

    @Inject(
        method = {"getHeartRate", "getSystolicBP", "getDiastolicBP", "getSpO2", "getRespiration", "getBodyTemp",
            "getBloodVolume", "getMood", "getRedCellFraction", "getPain"},
        at = @At("RETURN"), cancellable = true, remap = false
    )
    private static void doomedtraitsadd$fake(CallbackInfoReturnable<Float> cir) {
        // getId() = имя перехваченного метода
        cir.setReturnValue(HallucinationClient.fake(cir.getId(), cir.getReturnValueF()));
    }
}
