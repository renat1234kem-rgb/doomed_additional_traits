package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.SkillShift;
import com.deceasedcraft.doomedtraits.server.AnorexiaStart;
import net.mattlives.doomedmatu.capability.DoomedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Слабоумие: интеллект на 4 уровня ниже (стартует с 6), опыт интеллекта -25%.
 * Анорексия: сила и стойкость на 2 уровня ниже (стартуют с 8), плюс стартовый недовес.
 *
 * Сдвиг сделан на геттерах, а не записью в сохранение: так он переживает смерть,
 * сброс навыков и смену версии без собственного хранилища.
 */
@Mixin(value = DoomedData.class, remap = false)
public abstract class DoomedDataMixin {
    @Inject(method = "getIntelligence", at = @At("RETURN"), cancellable = true, remap = false)
    private void doomedtraitsadd$intLevel(CallbackInfoReturnable<Float> cir) {
        if (AddTraits.active((DoomedData) (Object) this, AddTrait.DEMENTIA)) {
            cir.setReturnValue(SkillShift.level(cir.getReturnValueF(), AddTraits.DEMENTIA_INT_LEVELS));
        }
    }

    @Inject(method = "getExpIntelligence", at = @At("RETURN"), cancellable = true, remap = false)
    private void doomedtraitsadd$intExp(CallbackInfoReturnable<Float> cir) {
        if (AddTraits.active((DoomedData) (Object) this, AddTrait.DEMENTIA)) {
            cir.setReturnValue(SkillShift.exp(cir.getReturnValueF(), AddTraits.DEMENTIA_INT_LEVELS));
        }
    }

    @ModifyVariable(method = "addIntelligenceXp", at = @At("HEAD"), argsOnly = true, remap = false)
    private float doomedtraitsadd$intXpGain(float xp) {
        return AddTraits.active((DoomedData) (Object) this, AddTrait.DEMENTIA) ? xp * AddTraits.DEMENTIA_XP_MULT : xp;
    }

    @Inject(method = "getSkillStrength", at = @At("RETURN"), cancellable = true, remap = false)
    private void doomedtraitsadd$strLevel(CallbackInfoReturnable<Float> cir) {
        if (AddTraits.active((DoomedData) (Object) this, AddTrait.ANOREXIA)) {
            cir.setReturnValue(SkillShift.level(cir.getReturnValueF(), AddTraits.ANOREXIA_LEVELS));
        }
    }

    @Inject(method = "getExpStrength", at = @At("RETURN"), cancellable = true, remap = false)
    private void doomedtraitsadd$strExp(CallbackInfoReturnable<Float> cir) {
        if (AddTraits.active((DoomedData) (Object) this, AddTrait.ANOREXIA)) {
            cir.setReturnValue(SkillShift.exp(cir.getReturnValueF(), AddTraits.ANOREXIA_LEVELS));
        }
    }

    @Inject(method = "getSkillResilience", at = @At("RETURN"), cancellable = true, remap = false)
    private void doomedtraitsadd$resLevel(CallbackInfoReturnable<Float> cir) {
        if (AddTraits.active((DoomedData) (Object) this, AddTrait.ANOREXIA)) {
            cir.setReturnValue(SkillShift.level(cir.getReturnValueF(), AddTraits.ANOREXIA_LEVELS));
        }
    }

    @Inject(method = "getExpResilience", at = @At("RETURN"), cancellable = true, remap = false)
    private void doomedtraitsadd$resExp(CallbackInfoReturnable<Float> cir) {
        if (AddTraits.active((DoomedData) (Object) this, AddTrait.ANOREXIA)) {
            cir.setReturnValue(SkillShift.exp(cir.getReturnValueF(), AddTraits.ANOREXIA_LEVELS));
        }
    }

    /** Новое тело после смерти: Doomed обнуляет вес, возвращаем анорексику недовес. */
    @Inject(method = "resetVitals", at = @At("TAIL"), remap = false)
    private void doomedtraitsadd$afterResetVitals(CallbackInfo ci) {
        AnorexiaStart.apply((DoomedData) (Object) this);
    }
}
