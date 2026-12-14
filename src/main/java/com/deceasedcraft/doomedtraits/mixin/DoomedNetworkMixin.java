package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.DoctorView;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.network.DoomedNetwork;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DoomedNetwork.class, remap = false)
public abstract class DoomedNetworkMixin {

    /** Пациента только что синхронизировали (после лечения и т. п.): сразу обновляем панель у его докторов. */
    @Inject(method = "syncTo", at = @At("HEAD"), remap = false)
    private static void doomedtraitsadd$pushToDoctors(ServerPlayer player, DoomedData data, CallbackInfo ci) {
        DoctorView.onPatientSynced(player);
    }
}
