package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.server.DoctorView;
import java.lang.reflect.Method;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.ConsentGate;
import net.mattlives.doomedmatu.body.CoopMedical;
import net.mattlives.doomedmatu.body.DrugType;
import net.mattlives.doomedmatu.body.TreatmentKind;
import net.mattlives.doomedmatu.network.DoomedNetwork;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Доктор лечит пациента из его панели без запроса согласия (отключается в конфиге doctor_skips_consent).
 * Раньше каждое лечение/укол/ампутация ждало, пока пациент нажмёт «принять», а отказ блокировал доктора на полминуты.
 * Доступ к снаряжению пациента сюда не входит: там согласие остаётся.
 */
@Mixin(value = ConsentGate.class, remap = false)
public abstract class ConsentGateMixin {

    @Inject(method = "clears", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$clears(
        ServerPlayer healer, ServerPlayer patient, TreatmentKind kind, BodyPart part, float amount, CallbackInfoReturnable<Boolean> cir
    ) {
        if (DoctorView.skipsConsent(healer, patient)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "requestDeferredTreatment", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$deferred(
        ServerPlayer healer, ServerPlayer patient, TreatmentKind kind, BodyPart part, CallbackInfoReturnable<Boolean> cir
    ) {
        if (DoctorView.skipsConsent(healer, patient)) {
            cir.setReturnValue(true);
        }
    }

    /** То же, что делает Doomed при выключенном согласии на уколы: открыть мини-игру сразу и уведомить пациента. */
    @Inject(method = "requestInjection", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doomedtraitsadd$injection(
        ServerPlayer healer, ServerPlayer patient, BodyPart part, DrugType drug, boolean mixed, CallbackInfo ci
    ) {
        if (!DoctorView.skipsConsent(healer, patient)) {
            return;
        }
        try {
            // Эти методы Doomed закрыты внутри пакета, поэтому вызываем через рефлексию
            if (mixed) {
                invoke("openAuthorizedMixedInjection", new Class<?>[] {ServerPlayer.class, ServerPlayer.class, BodyPart.class}, healer, patient, part);
            } else {
                invoke("openAuthorizedInjection", new Class<?>[] {ServerPlayer.class, ServerPlayer.class, BodyPart.class, DrugType.class, boolean.class},
                    healer, patient, part, drug, false);
            }
            DoomedNetwork.sendCoopNotice(patient, healer.getGameProfile().getName(), healer.getMainHandItem().getHoverName().getString());
            ci.cancel();
        } catch (ReflectiveOperationException | RuntimeException e) {
            DoomedTraitsAdditions.LOGGER.warn("Doctor: не удалось открыть укол без согласия, оставляю обычный запрос", e);
        }
    }

    private static void invoke(String name, Class<?>[] types, Object... args) throws ReflectiveOperationException {
        Method m = CoopMedical.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        m.invoke(null, args);
    }
}
