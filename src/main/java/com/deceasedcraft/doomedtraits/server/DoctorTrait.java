package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import net.mattlives.doomedmatu.body.TreatmentService;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.entity.RagdollPuppet;
import net.mattlives.doomedmatu.item.AedItem;
import net.mattlives.doomedmatu.item.AntibioticItem;
import net.mattlives.doomedmatu.item.BloodBagItem;
import net.mattlives.doomedmatu.item.DefibrillatorItem;
import net.mattlives.doomedmatu.item.DressingItem;
import net.mattlives.doomedmatu.item.FluidSyringeItem;
import net.mattlives.doomedmatu.item.LimbMedItem;
import net.mattlives.doomedmatu.item.MedDrinkItem;
import net.mattlives.doomedmatu.item.ProstheticItem;
import net.mattlives.doomedmatu.item.RevivolItem;
import net.mattlives.doomedmatu.item.SplintItem;
import net.mattlives.doomedmatu.item.SyringeItem;
import net.mattlives.doomedmatu.item.TransplantOrganItem;
import net.mattlives.doomedmatu.registry.DoomedItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Доктор: ПКМ по другому игроку с лечебным предметом в руке открывает у доктора обычную панель здоровья Doomed,
 * но с данными пациента (см. DoctorView). Планшет не нужен.
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DoctorTrait {
    private DoctorTrait() {
    }

    /** Лечебный предмет: ровно то, с чем Doomed умеет работать при лечении другого игрока (без угадывания по названию). */
    public static boolean isMedical(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item i = stack.getItem();
        return i instanceof AedItem || i instanceof AntibioticItem || i instanceof BloodBagItem || i instanceof DefibrillatorItem
            || i instanceof DressingItem || i instanceof FluidSyringeItem || i instanceof MedDrinkItem || i instanceof RevivolItem
            || i instanceof SplintItem || i instanceof SyringeItem || i instanceof LimbMedItem || i instanceof ProstheticItem
            || i instanceof TransplantOrganItem
            || stack.is(DoomedItems.TWEEZERS.get()) || stack.is(DoomedItems.WRENCH.get()) || stack.is(DoomedItems.TOURNIQUET.get())
            || stack.is(DoomedItems.SALINE.get()) || stack.is(DoomedItems.CHEST_DRAIN.get()) || stack.is(DoomedItems.SAW.get())
            || TreatmentService.isDisinfectingSupply(stack) || stack.is(TreatmentService.CAUTERIZING_FLAMES);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer doctor)) {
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
        if (d == null || !d.isActive() || d.isDowned() || !AddTraits.active(d, AddTrait.DOCTOR) || !isMedical(doctor.getMainHandItem())) {
            return;
        }
        if (patient.level() != doctor.level() || doctor.distanceToSqr(patient) > 36.0) {
            return;
        }
        DoctorView.begin(doctor, patient);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
