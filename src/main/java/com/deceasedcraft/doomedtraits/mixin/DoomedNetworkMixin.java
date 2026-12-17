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
     * Когда мы отправляем доктору данные пациента, syncTo считает «игроком» самого доктора. Его визуальную рассылку
     * (швы, жгуты, бинты на модели игрока) отключаем: иначе все видели бы на докторе раны пациента.
     */
    @Inject(method = "maybeBroadcastTransformVisual", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$noVisualForDoctor(ServerPlayer player, DoomedData data, CallbackInfo ci) {
        if (DoctorView.REENTRY.get()) {
            ci.cancel();
        }
    }

    /** Журнал ран привязан к id игрока: ран пациента в журнал самого доктора не пишем (их доктор получает отдельно). */
    @Inject(method = "sendWoundLedgerIfChanged", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$noLedgerForDoctor(ServerPlayer player, DoomedData data, CallbackInfo ci) {
        if (DoctorView.REENTRY.get()) {
            ci.cancel();
        }
    }
}
