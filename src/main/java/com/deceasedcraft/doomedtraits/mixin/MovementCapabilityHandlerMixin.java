package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import net.mattlives.doomedmatu.body.MovementCapabilityHandler;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Кровавая баня: штрафы Doomed к скорости, скорости атаки и силе атаки (боль, настроение и т. д.) слабее на 70%.
 * Положительные бонусы не трогаем, меняем только отрицательные значения.
 */
@Mixin(value = MovementCapabilityHandler.class, remap = false)
public abstract class MovementCapabilityHandlerMixin {

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private static void doomedtraitsadd$begin(ServerPlayer sp, DoomedData d, CallbackInfo ci) {
        AddTraits.BLOOD_BATH_TICK.set(AddTraits.active(d, AddTrait.BLOOD_BATH));
    }

    @Inject(method = "tick", at = @At("RETURN"), remap = false)
    private static void doomedtraitsadd$end(ServerPlayer sp, DoomedData d, CallbackInfo ci) {
        AddTraits.BLOOD_BATH_TICK.set(Boolean.FALSE);
    }

    @ModifyVariable(method = {"applyAttackDamage", "applyAttackSpeed"}, at = @At("HEAD"), argsOnly = true, remap = false)
    private static float doomedtraitsadd$softAttack(float amount) {
        return AddTraits.BLOOD_BATH_TICK.get() && amount < 0.0F ? amount * AddTraits.BLOOD_BATH_DEBUFF_LEFT : amount;
    }

    @ModifyArg(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;<init>(Ljava/util/UUID;Ljava/lang/String;DLnet/minecraft/world/entity/ai/attributes/AttributeModifier$Operation;)V",
            remap = false
        ),
        index = 2,
        remap = false,
        require = 0
    )
    private static double doomedtraitsadd$softLegSpeed(double amount) {
        return AddTraits.BLOOD_BATH_TICK.get() && amount < 0.0 ? amount * AddTraits.BLOOD_BATH_DEBUFF_LEFT : amount;
    }
}
