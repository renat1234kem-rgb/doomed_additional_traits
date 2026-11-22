package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import net.mattlives.doomedmatu.body.CardiovascularHandler;
import net.mattlives.doomedmatu.capability.DoomedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Кровавая баня: пока сознание удерживается трейтом, логика смерти Doomed должна считать игрока бессознательным,
 * иначе мозг умирает почти незаметно медленно. Остальных игроков это не затрагивает.
 */
@Mixin(value = CardiovascularHandler.class, remap = false)
public abstract class CardiovascularHandlerMixin {

    @Redirect(
        method = "applyHypotensionCollapse",
        at = @At(
            value = "INVOKE",
            target = "Lnet/mattlives/doomedmatu/capability/DoomedData;getConsciousness()F",
            remap = false
        ),
        remap = false
    )
    private static float doomedtraitsadd$consciousnessForDeath(DoomedData d) {
        return AddTraits.active(d, AddTrait.BLOOD_BATH) ? 0.0F : d.getConsciousness();
    }
}
