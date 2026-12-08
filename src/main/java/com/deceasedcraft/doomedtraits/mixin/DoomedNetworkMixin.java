package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.DoctorView;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.network.DoomedNetwork;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Пока доктор смотрит пациента, его клиенту вместо его собственных данных уходят данные пациента. */
@Mixin(value = DoomedNetwork.class, remap = false)
public abstract class DoomedNetworkMixin {

    /** Пациента только что синхронизировали (после лечения и т. п.): сразу обновляем панель у его докторов. */
    @Inject(method = "syncTo", at = @At("HEAD"), remap = false)
    private static void doomedtraitsadd$pushToDoctors(ServerPlayer player, DoomedData data, CallbackInfo ci) {
        DoctorView.onPatientSynced(player);
    }

    @Inject(method = "syncTo", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$doctorView(ServerPlayer player, DoomedData data, CallbackInfo ci) {
        if (DoctorView.REENTRY.get()) {
            return;
        }
        ServerPlayer patient = DoctorView.patientOf(player);
        if (patient == null || data != DoomedDataUtil.get(player).orElse(null)) {
            return;
        }
        DoomedData patientData = DoomedDataUtil.get(patient).orElse(null);
        if (patientData == null) {
            return;
        }
        DoctorView.REENTRY.set(Boolean.TRUE);
        try {
            DoomedNetwork.syncTo(player, patientData);
        } finally {
            DoctorView.REENTRY.set(Boolean.FALSE);
        }
        ci.cancel();
    }
}
