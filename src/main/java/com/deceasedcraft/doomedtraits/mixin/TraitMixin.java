package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.AddTraits;
import net.mattlives.doomedmatu.body.Trait;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Учим Doomed про наши биты: известные биты, баланс очков и совместимость. */
@Mixin(value = Trait.class, remap = false)
public abstract class TraitMixin {

    @Inject(method = "knownMask", at = @At("RETURN"), cancellable = true, remap = false)
    private static void doomedtraitsadd$knownMask(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(cir.getReturnValueI() | AddTraits.OUR_MASK);
    }

    @Inject(method = "balance", at = @At("RETURN"), cancellable = true, remap = false)
    private static void doomedtraitsadd$balance(int mask, CallbackInfoReturnable<Integer> cir) {
        // У Doomed: баланс = бюджет - сумма цен. Наши цены отрицательные -> баланс растёт.
        cir.setReturnValue(cir.getReturnValueI() - AddTraits.cost(mask));
    }

    @Inject(method = "valid", at = @At("RETURN"), cancellable = true, remap = false)
    private static void doomedtraitsadd$valid(int mask, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && AddTraits.conflicts(mask)) {
            cir.setReturnValue(false);
        }
    }
}
