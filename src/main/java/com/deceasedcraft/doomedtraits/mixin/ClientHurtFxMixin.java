package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.client.PatientSwap;
import net.mattlives.doomedmatu.client.ClientHurtFx;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Пока панели подставлены данные пациента, глобальные эффекты смерти и ударов (тряска, затемнение, давление)
 * обновлять нельзя: они общие для всего клиента и иначе доктор трясся бы от остановки сердца пациента.
 */
@Mixin(value = ClientHurtFx.class, remap = false)
public abstract class ClientHurtFxMixin {
    @Inject(method = "hit", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$skipForPatient(float force, CallbackInfo ci) {
        if (PatientSwap.isActive()) {
            ci.cancel();
        }
    }
}
