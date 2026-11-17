package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.AnorexiaStart;
import com.mojang.brigadier.context.CommandContext;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.command.DoomCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Момент подтверждения выбора черт: здесь применяем стартовые эффекты (недовес). */
@Mixin(value = DoomCommand.class, remap = false)
public abstract class DoomCommandMixin {

    @Inject(
        method = "applyTraits",
        at = @At(
            value = "INVOKE",
            target = "Lnet/mattlives/doomedmatu/capability/DoomedData;reconcileTraitHeadStarts(I)Z",
            shift = At.Shift.AFTER,
            remap = false
        ),
        remap = false
    )
    private static void doomedtraitsadd$afterTraitsApplied(
        CommandContext<CommandSourceStack> ctx, ServerPlayer sp, int mask, CallbackInfoReturnable<Integer> cir
    ) {
        // Следом Doomed сам вызывает DoomedDataUtil.sync(sp), так что отдельная синхронизация не нужна.
        DoomedDataUtil.get(sp).ifPresent(AnorexiaStart::apply);
    }
}
