package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.client.PatientSwap;
import net.mattlives.doomedmatu.client.hud.VitalsTrend;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Стрелки «растёт/падает» считаются по самому игроку: на панели пациента их не показываем. */
@Mixin(value = VitalsTrend.class, remap = false)
public abstract class VitalsTrendMixin {
    @Inject(method = "direction", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$noTrendForPatient(int channel, CallbackInfoReturnable<Integer> cir) {
        if (PatientSwap.isActive()) {
            cir.setReturnValue(0);
        }
    }
}
