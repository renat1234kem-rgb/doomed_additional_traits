package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.entity.RagdollPuppet;
import net.mattlives.doomedmatu.item.AedItem;
import net.mattlives.doomedmatu.item.AntibioticItem;
import net.mattlives.doomedmatu.item.BloodBagItem;
import net.mattlives.doomedmatu.item.DefibrillatorItem;
import net.mattlives.doomedmatu.item.DressingItem;
import net.mattlives.doomedmatu.item.FluidSyringeItem;
import net.mattlives.doomedmatu.item.MedDrinkItem;
import net.mattlives.doomedmatu.item.RevivolItem;
import net.mattlives.doomedmatu.item.SplintItem;
import net.mattlives.doomedmatu.item.SyringeItem;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Доктор: ПКМ по другому игроку с лечебным предметом в руке открывает у доктора обычную панель здоровья Doomed,
 * но с данными пациента (см. DoctorView). Планшет не нужен.
 */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DoctorTrait {
    private static final String[] MEDICAL_WORDS = {
        "bandage", "dressing", "splint", "tourniquet", "syringe", "antibiotic", "painkiller", "pill", "suture", "gauze",
        "medkit", "aed", "defib", "revivol", "morphine", "fentanyl", "charcoal", "bloodbag", "blood_bag", "ointment",
        "stapler", "staple", "scalpel", "forceps", "clamp", "needle", "thread", "stitch", "hemostat", "tweezers", "probe",
        "drain", "cast", "brace", "saline", "plasma", "iv_", "inhaler", "nocifen", "antiseptic", "alcohol", "iodine"
    };

    private DoctorTrait() {
    }

    /** Лечебный предмет: медицинские классы Doomed либо подходящее слово в id предмета Doomed. */
    public static boolean isMedical(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item i = stack.getItem();
        if (i instanceof AedItem || i instanceof AntibioticItem || i instanceof BloodBagItem || i instanceof DefibrillatorItem
            || i instanceof DressingItem || i instanceof FluidSyringeItem || i instanceof MedDrinkItem || i instanceof RevivolItem
            || i instanceof SplintItem || i instanceof SyringeItem) {
            return true;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(i);
        if (key == null || !key.getNamespace().equals("doomedmatu")) {
            return false;
        }
        String path = key.getPath();
        for (String w : MEDICAL_WORDS) {
            if (path.contains(w)) {
                return true;
            }
        }
        return false;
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
        if (d == null || !d.isActive() || !AddTraits.active(d, AddTrait.DOCTOR) || !isMedical(doctor.getMainHandItem())) {
            return;
        }
        if (d.isDowned() || patient.level() != doctor.level() || doctor.distanceToSqr(patient) > 36.0) {
            return;
        }
        DoctorView.begin(doctor, patient);
        boolean ok = true;
        if (ok) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}
