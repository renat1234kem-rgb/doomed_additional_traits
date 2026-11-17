package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import java.util.List;
import net.mattlives.doomedmatu.body.VomitHandler;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.config.DoomedConfig;
import net.mattlives.doomedmatu.entity.DoomedTrader;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Серверные эффекты: лактоза, вегетарианство, социофобия. */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AdditionalTraitEvents {
    // --- настройки, которые можно подкрутить ---
    private static final float VEGETARIAN_MOOD_HIT = -10.0F;
    private static final float VEGETARIAN_MOOD_HIT_ANAEMIC = -5.0F;
    private static final float VEGETARIAN_VOMIT_CHANCE_ANAEMIC = 0.20F;
    /** RBC ниже этой доли разрешает мясо (0.75 = 75%). */
    private static final float VEGETARIAN_RBC_THRESHOLD = 0.75F;

    private static final double SOCIAL_RADIUS = 6.0;
    /** Падение настроения в секунду (в единицах Doomed, умножается на paceFactor). */
    private static final float SOCIAL_DRAIN_PER_SECOND = 0.06F;
    /** Выше этого порога социофобия давит настроение, ниже - перестаёт. */
    private static final float SOCIAL_MOOD_FLOOR = -45.0F;

    private AdditionalTraitEvents() {
    }

    @SubscribeEvent
    public static void onFinishUsing(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.level().isClientSide()) {
            return;
        }
        ItemStack stack = event.getItem();
        if (!FoodClassifier.isConsumable(stack)) {
            return;
        }
        DoomedDataUtil.get(sp).ifPresent(d -> {
            if (!d.isActive()) {
                return;
            }
            if (AddTraits.active(d, AddTrait.LACTOSE_INTOLERANCE) && FoodClassifier.isDairy(stack)) {
                VomitHandler.triggerVomit(sp, d);
            }
            if (AddTraits.active(d, AddTrait.VEGETARIAN) && FoodClassifier.isMeat(stack)) {
                applyMeatReaction(sp, d);
            }
        });
    }

    /** Торт ест не через предмет, а правым кликом по блоку. */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.level().isClientSide()) {
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(sp.level().getBlockState(event.getPos()).getBlock() instanceof CakeBlock) || !sp.canEat(false)) {
            return;
        }
        DoomedDataUtil.get(sp).ifPresent(d -> {
            if (d.isActive() && AddTraits.active(d, AddTrait.LACTOSE_INTOLERANCE)) {
                VomitHandler.triggerVomit(sp, d);
            }
        });
    }

    private static void applyMeatReaction(ServerPlayer sp, DoomedData d) {
        boolean anaemic = d.getRedCellFraction() < VEGETARIAN_RBC_THRESHOLD;
        if (!anaemic) {
            VomitHandler.triggerVomit(sp, d);
            d.addHappiness(VEGETARIAN_MOOD_HIT);
        } else {
            d.addHappiness(VEGETARIAN_MOOD_HIT_ANAEMIC);
            if (sp.getRandom().nextFloat() < VEGETARIAN_VOMIT_CHANCE_ANAEMIC) {
                VomitHandler.triggerVomit(sp, d);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) {
            return;
        }
        if (sp.tickCount % 20 != 0 || !sp.isAlive() || sp.isSpectator()) {
            return;
        }
        DoomedDataUtil.get(sp).ifPresent(d -> {
            if (!d.isActive() || !AddTraits.active(d, AddTrait.SOCIOPHOBIA)) {
                return;
            }
            // Не загоняем игрока в депрессию: ниже порога эффект выключается.
            if (d.getMood() <= SOCIAL_MOOD_FLOOR) {
                return;
            }
            if (isCrowded(sp)) {
                d.addHappinessRaw(-SOCIAL_DRAIN_PER_SECOND * (float) DoomedConfig.paceFactor());
            }
        });
    }

    /** Рядом (~6 блоков) другой игрок или торговец Doomed. */
    private static boolean isCrowded(ServerPlayer sp) {
        if (!(sp.level() instanceof ServerLevel level)) {
            return false;
        }
        AABB box = sp.getBoundingBox().inflate(SOCIAL_RADIUS);
        double maxSq = SOCIAL_RADIUS * SOCIAL_RADIUS;
        List<Player> players = level.getEntitiesOfClass(
            Player.class, box, p -> p != sp && p.isAlive() && !p.isSpectator() && p.distanceToSqr(sp) <= maxSq
        );
        if (!players.isEmpty()) {
            return true;
        }
        List<DoomedTrader> traders = level.getEntitiesOfClass(
            DoomedTrader.class, box, t -> t.isAlive() && t.distanceToSqr(sp) <= maxSq
        );
        return !traders.isEmpty();
    }
}
