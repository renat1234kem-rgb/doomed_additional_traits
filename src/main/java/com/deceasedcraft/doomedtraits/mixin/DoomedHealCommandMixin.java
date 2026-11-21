package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.EffectReset;
import net.mattlives.doomedmatu.command.DoomedHealCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** /doomedheal полностью лечит игрока, поэтому останавливаем и наши эффекты (иначе звук и экран жажды убийства зависали). */
@Mixin(value = DoomedHealCommand.class, remap = false)
public abstract class DoomedHealCommandMixin {

    @Inject(method = "heal", at = @At("HEAD"), remap = false)
    private static void doomedtraitsadd$clear(CommandSourceStack src, ServerPlayer target, CallbackInfoReturnable<Integer> cir) {
        EffectReset.clearAll(target);
    }
}
