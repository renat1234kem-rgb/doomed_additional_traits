package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.DoctorView;
import net.mattlives.doomedmatu.body.OripathySync;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Пересылка пациента доктору не должна рассылать всем орипатию пациента под id доктора. */
@Mixin(value = OripathySync.class, remap = false)
public abstract class OripathySyncMixin {
    @Inject(method = "sync", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$notForDoctorView(ServerPlayer player, DoomedData data, CallbackInfo ci) {
        if (DoctorView.REENTRY.get()) {
            ci.cancel();
        }
    }
}
