package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.server.BloodBath;
import net.mattlives.doomedmatu.body.BloodHandler;
import net.mattlives.doomedmatu.body.CardiovascularHandler;
import net.mattlives.doomedmatu.body.DeathHandler;
import net.mattlives.doomedmatu.body.RespirationHandler;
import net.mattlives.doomedmatu.capability.DoomedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Кровавая баня: мозг умирает только от того, что убило бы и без черты. Логике урона мозгу (кровопотеря, агония,
 * обвал давления, нехватка кислорода) отдаётся сознание, которое было бы без черты. Остальных игроков это не меняет.
 */
@Mixin(value = {BloodHandler.class, DeathHandler.class, CardiovascularHandler.class, RespirationHandler.class}, remap = false)
public abstract class DeathConsciousnessMixin {
    @Redirect(
        method = {"tick", "applyHypotensionCollapse"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/mattlives/doomedmatu/capability/DoomedData;getConsciousness()F",
            remap = false
        ),
        remap = false
    )
    private static float doomedtraitsadd$consciousnessForDeath(DoomedData d) {
        return BloodBath.naturalConsciousness(d);
    }
}
