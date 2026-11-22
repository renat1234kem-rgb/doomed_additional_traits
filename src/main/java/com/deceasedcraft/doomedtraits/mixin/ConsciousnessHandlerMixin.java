package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.server.BloodBath;
import net.mattlives.doomedmatu.body.ConsciousnessHandler;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Кровавая баня: любая причина потери сознания оставляет сознание на 35, а каждая следующая причина отнимает ещё 10.
 * Сон (кровать, дрёма) не затрагивается.
 */
@Mixin(value = ConsciousnessHandler.class, remap = false)
public abstract class ConsciousnessHandlerMixin {

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private static void doomedtraitsadd$begin(ServerPlayer sp, DoomedData d, CallbackInfo ci) {
        AddTraits.CONS_PLAYER.set(sp);
        AddTraits.CONS_DATA.set(d);
    }

    @Inject(method = "tick", at = @At("RETURN"), remap = false)
    private static void doomedtraitsadd$end(ServerPlayer sp, DoomedData d, CallbackInfo ci) {
        AddTraits.CONS_PLAYER.remove();
        AddTraits.CONS_DATA.remove();
    }

    @ModifyArg(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/mattlives/doomedmatu/capability/DoomedData;setConsciousness(F)V",
            remap = false
        ),
        index = 0,
        remap = false
    )
    private static float doomedtraitsadd$floor(float consciousness) {
        ServerPlayer sp = AddTraits.CONS_PLAYER.get();
        DoomedData d = AddTraits.CONS_DATA.get();
        if (sp == null || d == null || consciousness >= 35.0F || sp.isSleeping() || d.isNapping()
            || !AddTraits.active(d, AddTrait.BLOOD_BATH)) {
            return consciousness;
        }
        float floor = BloodBath.consciousnessFloor(d);
        return floor > consciousness ? floor : consciousness;
    }
}
