package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.server.BloodBath;
import net.mattlives.doomedmatu.body.ConsciousnessHandler;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.config.DoomedConfig;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Кровавая баня: любая причина потери сознания оставляет сознание на 35, а каждая следующая причина отнимает ещё 10.
 * Сон (кровать, дрёма) не затрагивается.
 *
 * <p>Doomed считает новое сознание из предыдущего. Ему на вход отдаётся сознание «без черты», поэтому на выходе
 * получается ровно то, что было бы без неё; это значение запоминается для логики смерти, а игроку остаётся удержанное.
 */
@Mixin(value = ConsciousnessHandler.class, remap = false)
public abstract class ConsciousnessHandlerMixin {
    @Unique
    private static int doomedtraitsadd$unconsciousBefore;
    @Unique
    private static float doomedtraitsadd$natural;

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private static void doomedtraitsadd$begin(ServerPlayer sp, DoomedData d, CallbackInfo ci) {
        AddTraits.CONS_PLAYER.set(sp);
        AddTraits.CONS_DATA.set(d);
        doomedtraitsadd$unconsciousBefore = d.getUnconsciousTicks();
    }

    @Redirect(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/mattlives/doomedmatu/capability/DoomedData;getConsciousness()F",
            remap = false
        ),
        remap = false
    )
    private static float doomedtraitsadd$naturalInput(DoomedData d) {
        return BloodBath.naturalConsciousness(d);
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
        doomedtraitsadd$natural = consciousness;
        if (sp == null || d == null || consciousness >= 35.0F || sp.isSleeping() || d.isNapping()
            || !AddTraits.active(d, AddTrait.BLOOD_BATH)) {
            return consciousness;
        }
        float floor = BloodBath.consciousnessFloor(d);
        return floor > consciousness ? floor : consciousness;
    }

    @Inject(method = "tick", at = @At("RETURN"), remap = false)
    private static void doomedtraitsadd$end(ServerPlayer sp, DoomedData d, CallbackInfo ci) {
        AddTraits.CONS_PLAYER.remove();
        AddTraits.CONS_DATA.remove();
        if (!AddTraits.active(d, AddTrait.BLOOD_BATH)) {
            BloodBath.forgetConsciousness(d);
            return;
        }
        float held = d.getConsciousness();
        BloodBath.rememberConsciousness(d, doomedtraitsadd$natural, held);
        // Doomed посчитал эти два поля по сознанию «без черты», а игрок в сознании
        d.setUnconsciousTicks(held < 20.0F ? doomedtraitsadd$unconsciousBefore + 1 : 0);
        if (doomedtraitsadd$natural <= 0.0F && held > 0.0F && d.getShock() > 0.0F) {
            d.setShock(d.getShock() - 10.0F * (float) DoomedConfig.paceFactor() / 20.0F);
        }
    }
}
