package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.server.BloodBath;
import net.mattlives.doomedmatu.body.CardiovascularHandler;
import net.mattlives.doomedmatu.capability.DoomedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Кровавая баня: пока сознание удерживается трейтом из-за настоящей причины (остановка сердца и т. п.), логика смерти Doomed
 * считает игрока бессознательным, иначе мозг умирает почти незаметно медленно. Без такой причины (например, просто
 * сильное кровотечение при нормальном сознании) значение не подменяется. Остальных игроков это не затрагивает.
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
        return AddTraits.active(d, AddTrait.BLOOD_BATH) && BloodBath.consciousnessReasons(d) > 0 ? 0.0F : d.getConsciousness();
    }
}
