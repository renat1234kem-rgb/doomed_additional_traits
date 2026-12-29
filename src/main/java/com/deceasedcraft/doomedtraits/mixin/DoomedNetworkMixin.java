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

    /**
     * Когда мы отправляем доктору данные пациента, syncTo считает «игроком» самого доктора. Всё, что он при этом
     * рассылает под id игрока (швы и бинты на модели, журнал ран, протезы и ампутации), отключаем:
     * иначе все видели бы это на теле доктора.
     */
    @Inject(
        method = {"maybeBroadcastTransformVisual", "sendWoundLedgerIfChanged", "broadcastProstheticVisual"},
        at = @At("HEAD"), cancellable = true, remap = false
    )
    private static void doomedtraitsadd$noBroadcastForDoctor(ServerPlayer player, DoomedData data, CallbackInfo ci) {
        if (DoctorView.REENTRY.get()) {
            ci.cancel();
        }
    }
}
