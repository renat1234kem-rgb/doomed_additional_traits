package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.entity.RagdollPuppet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Доктор: ПКМ по другому игроку открывает у доктора обычную панель здоровья Doomed с данными пациента (см. DoctorView).
 * Предмет в руке не нужен; Shift + ПКМ оставляет обычное взаимодействие Doomed.
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DoctorTrait {
    private DoctorTrait() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer doctor) || doctor.isShiftKeyDown()) {
            return;
        }
        Entity target = event.getTarget();
        if (target instanceof RagdollPuppet puppet) {
            target = puppet.owner();
        }
        if (!(target instanceof ServerPlayer patient) || patient == doctor) {
            return;
        }
        DoomedData d = DoomedDataUtil.get(doctor).orElse(null);
        if (d == null || !d.isActive() || d.isDowned() || !AddTraits.active(d, AddTrait.DOCTOR)) {
            return;
        }
        if (patient.level() != doctor.level() || doctor.distanceToSqr(patient) > 36.0) {
            return;
        }
        if (!DoctorView.begin(doctor, patient)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
