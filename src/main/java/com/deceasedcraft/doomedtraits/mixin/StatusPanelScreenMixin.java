package com.deceasedcraft.doomedtraits.mixin;

import com.deceasedcraft.doomedtraits.client.ClientCoop;
import com.deceasedcraft.doomedtraits.client.ClientDoctor;
import com.deceasedcraft.doomedtraits.client.PatientSwap;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.CoopTreatmentType;
import net.mattlives.doomedmatu.client.screen.DirectPressureScreen;
import net.mattlives.doomedmatu.client.screen.DoomedScreen;
import net.mattlives.doomedmatu.client.screen.StatusPanelScreen;
import net.mattlives.doomedmatu.network.DoomedNetwork;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Панель здоровья Doomed. Всё, что она рисует и считает про тело, идёт с данными пациента (если смотрит доктор),
 * а эффекты самого экрана (дрожь руки от боли, затемнение) остаются по данным самого игрока. Плюс курсоры,
 * значки «занято» и кнопки доктора поверх панели.
 */
@Mixin(value = StatusPanelScreen.class, remap = false)
public abstract class StatusPanelScreenMixin {

    /**
     * Давление на рану в панели открывает экран «для себя» без разрешения. Доктору вместо него просим сервер
     * открыть давление на рану пациента.
     */
    @Inject(method = "openOverlay", at = @At("HEAD"), cancellable = true, remap = false)
    private void doomedtraitsadd$pressureOnPatient(DoomedScreen overlay, CallbackInfo ci) {
        if (ClientDoctor.isViewing() && overlay instanceof DirectPressureScreen) {
            BodyPart part = ClientCoop.pressurePart(overlay);
            if (part != null) {
                DoomedNetwork.sendBeginTreatment(CoopTreatmentType.PRESSURE, part);
                ci.cancel();
            }
        }
    }

    @Inject(method = "renderDoomed", at = @At("HEAD"), remap = false)
    private void doomedtraitsadd$doomedStart(GuiGraphics gg, float hx, float hy, float partialTick, CallbackInfo ci) {
        PatientSwap.enter();
    }

    @Inject(method = "renderDoomed", at = @At("RETURN"), remap = false)
    private void doomedtraitsadd$doomedEnd(GuiGraphics gg, float hx, float hy, float partialTick, CallbackInfo ci) {
        PatientSwap.exit();
    }

    @Inject(method = "renderBeforeHand", at = @At("HEAD"), remap = false)
    private void doomedtraitsadd$beforeStart(GuiGraphics gg, float hx, float hy, float partialTick, CallbackInfo ci) {
        PatientSwap.enter();
    }

    @Inject(method = "renderBeforeHand", at = @At("RETURN"), remap = false)
    private void doomedtraitsadd$beforeEnd(GuiGraphics gg, float hx, float hy, float partialTick, CallbackInfo ci) {
        PatientSwap.exit();
    }

    @Inject(method = "renderAboveHand", at = @At("HEAD"), remap = false)
    private void doomedtraitsadd$aboveStart(GuiGraphics gg, float hx, float hy, float partialTick, CallbackInfo ci) {
        ClientCoop.trackHand(hx, hy);
        PatientSwap.enter();
    }

    @Inject(method = "renderAboveHand", at = @At("RETURN"), remap = false)
    private void doomedtraitsadd$aboveEnd(GuiGraphics gg, float hx, float hy, float partialTick, CallbackInfo ci) {
        ClientCoop.drawOverlay(this, gg, hx, hy);
        PatientSwap.exit();
    }

    @Inject(method = "doMouseClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void doomedtraitsadd$clickStart(double hx, double hy, int button, CallbackInfoReturnable<Boolean> cir) {
        if (ClientCoop.click(hx, hy, button)) {
            cir.setReturnValue(true);
            return;
        }
        PatientSwap.enter();
    }

    @Inject(method = "doMouseClicked", at = @At("RETURN"), remap = false)
    private void doomedtraitsadd$clickEnd(double hx, double hy, int button, CallbackInfoReturnable<Boolean> cir) {
        PatientSwap.exit();
    }

    @Inject(method = "doMouseDragged", at = @At("HEAD"), remap = false)
    private void doomedtraitsadd$dragStart(double hx, double hy, int button, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        PatientSwap.enter();
    }

    @Inject(method = "doMouseDragged", at = @At("RETURN"), remap = false)
    private void doomedtraitsadd$dragEnd(double hx, double hy, int button, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        PatientSwap.exit();
    }

    @Inject(method = "doMouseReleased", at = @At("HEAD"), remap = false)
    private void doomedtraitsadd$releaseStart(double hx, double hy, int button, CallbackInfoReturnable<Boolean> cir) {
        PatientSwap.enter();
    }

    @Inject(method = "doMouseReleased", at = @At("RETURN"), remap = false)
    private void doomedtraitsadd$releaseEnd(double hx, double hy, int button, CallbackInfoReturnable<Boolean> cir) {
        PatientSwap.exit();
    }
}
