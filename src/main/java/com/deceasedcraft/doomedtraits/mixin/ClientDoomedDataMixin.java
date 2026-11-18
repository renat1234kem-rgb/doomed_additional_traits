package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.client.HallucinationClient;
import net.mattlives.doomedmatu.client.ClientDoomedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Лже-показатели в панели здоровья во время галлюцинации (только клиент). */
@Mixin(value = ClientDoomedData.class, remap = false)
public abstract class ClientDoomedDataMixin {

    @Inject(method = "getHeartRate", at = @At("RETURN"), cancellable = true, remap = false)
    private static void doomedtraitsadd$fakeHeart(CallbackInfoReturnable<Float> cir) {
        if (HallucinationClient.vitalsActive()) {
            cir.setReturnValue(HallucinationClient.fakeHeartRate());
        }
    }

    @Inject(method = "getSystolicBP", at = @At("RETURN"), cancellable = true, remap = false)
    private static void doomedtraitsadd$fakeBp(CallbackInfoReturnable<Float> cir) {
        if (HallucinationClient.vitalsActive()) {
            cir.setReturnValue(HallucinationClient.fakeSystolic());
        }
    }

    @Inject(method = "getSpO2", at = @At("RETURN"), cancellable = true, remap = false)
    private static void doomedtraitsadd$fakeSpo2(CallbackInfoReturnable<Float> cir) {
        if (HallucinationClient.vitalsActive()) {
            cir.setReturnValue(HallucinationClient.fakeSpO2());
        }
    }

    @Inject(method = "getRespiration", at = @At("RETURN"), cancellable = true, remap = false)
    private static void doomedtraitsadd$fakeResp(CallbackInfoReturnable<Float> cir) {
        if (HallucinationClient.vitalsActive()) {
            cir.setReturnValue(HallucinationClient.fakeRespiration());
        }
    }
}
