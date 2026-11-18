package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import net.mattlives.doomedmatu.body.ImaginaryFriend;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.config.DoomedConfig;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Хардкорная шизофрения: «пушистый друг» Doomed работает и без обычной черты «Шизофрения». */
@Mixin(value = ImaginaryFriend.class, remap = false)
public abstract class ImaginaryFriendMixin {

    @Inject(method = "eligible", at = @At("RETURN"), cancellable = true, remap = false)
    private static void doomedtraitsadd$hardcore(ServerPlayer player, DoomedData data, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()
            && data != null
            && data.isActive()
            && !data.isDeathPending()
            && !data.isRefusalPending()
            && player.isAlive()
            && !player.isSpectator()
            && DoomedConfig.traitsEnabled()
            && AddTraits.active(data, AddTrait.HARDCORE_SCHIZOPHRENIA)) {
            cir.setReturnValue(true);
        }
    }
}
