package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import net.mattlives.doomedmatu.body.DespairHandler;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Оптимист: эпизод отчаяния с глазом никогда не случается (вместо него обычный тяжёлый эпизод). */
@Mixin(value = DespairHandler.class, remap = false)
public abstract class DespairHandlerMixin {
    @Shadow(remap = false)
    private static void startEpisode(ServerPlayer sp, DoomedData d, int tier, boolean isEye, boolean bothEyes) {
        throw new AssertionError();
    }

    @Inject(method = "startEpisode", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$keepEyes(
        ServerPlayer sp, DoomedData d, int tier, boolean isEye, boolean bothEyes, CallbackInfo ci
    ) {
        // уровень 3 удаляет глаз даже без флага isEye
        if ((isEye || tier >= 3) && AddTraits.active(d, AddTrait.OPTIMIST)) {
            ci.cancel();
            startEpisode(sp, d, 2, false, false);
        }
    }
}
