package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.client.TraitScreenCategory;
import net.mattlives.doomedmatu.body.Trait;
import net.mattlives.doomedmatu.client.screen.TraitSelectScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** В режиме «дополнения» строки Doomed скрыты, поэтому наведение и клики по ним отключаем. */
@Mixin(value = TraitSelectScreen.class, remap = false)
public abstract class TraitSelectScreenMixin {

    @Inject(method = "traitAt", at = @At("RETURN"), cancellable = true, remap = false)
    private void doomedtraitsadd$hiddenInAdditions(double mx, double my, CallbackInfoReturnable<Trait> cir) {
        if (TraitScreenCategory.additionsMode()) {
            cir.setReturnValue(null);
        }
    }
}
