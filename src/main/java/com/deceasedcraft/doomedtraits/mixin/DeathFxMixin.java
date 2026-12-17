package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.client.PatientSwap;
import net.mattlives.doomedmatu.client.DeathFx;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Пока панели подставлены данные пациента, глобальные эффекты смерти и ударов (тряска, затемнение, давление)
 * обновлять нельзя: они общие для всего клиента и иначе доктор трясся бы от остановки сердца пациента.
 */
@Mixin(value = DeathFx.class, remap = false)
public abstract class DeathFxMixin {
    @Inject(method = "update", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$skipForPatient(CallbackInfo ci) {
        if (PatientSwap.isActive()) {
            ci.cancel();
        }
    }
}
