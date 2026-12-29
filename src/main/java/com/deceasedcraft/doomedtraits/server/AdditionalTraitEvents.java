package com.deceasedcraft.doomedtraits.server;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.AddTraits;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mattlives.doomedmatu.body.VomitHandler;
import net.mattlives.doomedmatu.capability.DoomedData;
import net.mattlives.doomedmatu.capability.DoomedDataUtil;
import net.mattlives.doomedmatu.config.DoomedConfig;
import net.mattlives.doomedmatu.entity.DoomedTrader;
import net.mattlives.doomedmatu.body.BodyPart;
import net.mattlives.doomedmatu.body.LimbData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Серверные эффекты: лактоза, вегетарианство, социофобия, заядлый курильщик, аура оптимиста, боязнь темноты. */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AdditionalTraitEvents {
    // --- вегетарианство ---
    private static final float VEGETARIAN_MOOD_HIT = -10.0F;
    private static final float VEGETARIAN_MOOD_HIT_ANAEMIC = -5.0F;
    private static final float VEGETARIAN_VOMIT_CHANCE_ANAEMIC = 0.20F;
    private static final float VEGETARIAN_RBC_THRESHOLD = 0.75F;

    // --- социофобия ---
    private static final double SOCIAL_RADIUS = 6.0;
    private static final float SOCIAL_DRAIN_PER_SECOND = 0.30F;
    private static final float SOCIAL_MOOD_FLOOR = -45.0F;

    // --- заядлый курильщик ---
    private static final float SMOKE_DEPENDENCE_FLOOR = 30.0F;
    /** Добавка к зависимости за каждую сигарету сверх обычных 2 (итого рост вдвое быстрее). */
    private static final float EXTRA_DEPENDENCE_PER_SMOKE = 2.0F;
    /** Сколько «сытости» никотином остаётся от обычной. */
    private static final float SATED_LEFT = 0.5F;
    /** Штраф настроения: +1 за каждые 24 с ломки, не больше 25 (максимум через 10 минут). */
    private static final float CRAVING_SECONDS_PER_MOOD = 24.0F;
    private static final float CRAVING_MAX_PENALTY = 25.0F;
    public static final String CRAVING_TAG = "dtaCraving";
    private static final String SMOKED_TAG = "dtaSmoked";
    /** Какая доля смолы от обычного всё же оседает в лёгких. */
    private static final float TAR_KEPT = 0.10F;
    /** Раз в сколько секунд лёгкие немного очищаются, и на сколько. */
    private static final int TAR_CLEAN_EVERY_SECONDS = 120;
    private static final float TAR_CLEAN_AMOUNT = 0.02F;

    // --- боязнь темноты ---
    private static final int DARK_LIGHT_LEVEL = 4;
    private static final int DARK_GRACE_SECONDS = 8;
    private static final float DARK_DRAIN_PER_SECOND = 0.25F;

    // --- аура оптимиста ---
    private static final double AURA_RADIUS = 6.0;

    private static final Map<UUID, Float> LAST_TAR = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> DARK_SECONDS = new ConcurrentHashMap<>();

    private AdditionalTraitEvents() {
    }

    // ================= еда =================

    @SubscribeEvent
    public static void onFinishUsing(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.level().isClientSide()) {
            return;
        }
        foodReaction(sp, event.getItem());
    }

    /** Лактоза и вегетарианство: игрок что-то съел или выпил. */
    public static void foodReaction(ServerPlayer sp, ItemStack stack) {
        if (!FoodClassifier.isConsumable(stack)) {
            return;
        }
        DoomedDataUtil.get(sp).ifPresent(d -> {
            if (!d.isActive()) {
                return;
            }
            if (AddTraits.active(d, AddTrait.LACTOSE_INTOLERANCE) && FoodClassifier.isDairy(stack, sp.level())) {
                VomitHandler.triggerVomit(sp, d);
            }
            if (AddTraits.active(d, AddTrait.VEGETARIAN) && FoodClassifier.isMeat(stack)) {
                applyMeatReaction(sp, d);
            }
        });
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        FoodClassifier.clearRecipeCache();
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
        Block block = sp.level().getBlockState(event.getPos()).getBlock();
        if (!(block instanceof CakeBlock || block instanceof CandleCakeBlock) || !sp.canEat(false)) {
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

    // ================= тик игрока =================

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) {
            return;
        }
        SchizoManager.tick(sp);
        PettingManager.projectileTick(sp);
        DoomedDataUtil.get(sp).ifPresent(d -> {
            DoctorView.tick(sp, d);
            if (d.isActive()) {
                TraitDrift.tick(d);
            }
        });
        if (sp.tickCount % 20 != 0 || !sp.isAlive() || sp.isSpectator()) {
            return;
        }
        DoomedDataUtil.get(sp).ifPresent(d -> {
            if (!d.isActive()) {
                return;
            }
            MoodEffects.tickSecond(sp, d);
            socialPhobia(sp, d);
            BloodBath.tick(sp, d);
            TraitSync.tick(sp, d);
            chainSmoker(sp, d);
            optimistAura(sp, d);
            fearOfDark(sp, d);
            TraitDrift.clot(d);
        });
    }

    private static void socialPhobia(ServerPlayer sp, DoomedData d) {
        if (!AddTraits.active(d, AddTrait.SOCIOPHOBIA) || d.getMood() <= SOCIAL_MOOD_FLOOR) {
            return;
        }
        if (isCrowded(sp)) {
            d.addHappinessRaw(-SOCIAL_DRAIN_PER_SECOND * (float) DoomedConfig.paceFactor());
        }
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

    // ================= заядлый курильщик =================

    private static void chainSmoker(ServerPlayer sp, DoomedData d) {
        UUID id = sp.getUUID();
        CompoundTag tag = sp.getPersistentData();
        if (!AddTraits.active(d, AddTrait.CHAIN_SMOKER)) {
            LAST_TAR.remove(id);
            tag.remove(CRAVING_TAG);
            tag.remove(SMOKED_TAG);
            MoodEffects.setCravingPenalty(d, 0.0F);
            return;
        }
        if (d.getNicotineDependence() < SMOKE_DEPENDENCE_FLOOR) {
            d.setNicotineDependence(SMOKE_DEPENDENCE_FLOOR);
        }

        int smoked = d.getCigarettesSmoked();
        int craving = tag.getInt(CRAVING_TAG);
        if (tag.contains(SMOKED_TAG) && smoked > tag.getInt(SMOKED_TAG)) {
            // только что покурил: зависимость растёт сильнее, а хватает сигареты ненадолго
            d.setNicotineDependence(d.getNicotineDependence() + EXTRA_DEPENDENCE_PER_SMOKE);
            d.setNicotineSated(d.getNicotineSated() * SATED_LEFT);
            craving = 0;
        } else if (d.isNicotineWithdrawing() && !sp.isSleeping()) {
            craving++;
        }
        tag.putInt(SMOKED_TAG, smoked);
        tag.putInt(CRAVING_TAG, craving);
        MoodEffects.setCravingPenalty(d, Math.min(CRAVING_MAX_PENALTY, craving / CRAVING_SECONDS_PER_MOOD));
        cravingSymptoms(sp, d, craving);
        reduceTar(sp, d);
    }

    private static void cravingSymptoms(ServerPlayer sp, DoomedData d, int craving) {
        if (craving >= 240) { // голова раскалывается
            LimbData head = d.getLimb(BodyPart.HEAD);
            head.setPain(Math.max(head.getPain(), craving >= 480 ? 22.0F : 14.0F));
        }
        if (craving >= 480) {
            d.setAdrenaline(Math.max(d.getAdrenaline(), 25.0F));
        }
        if (craving % 60 == 1) {
            sp.displayClientMessage(Component.translatable("doomed_traits_additions.craving."
                + (craving < 240 ? 1 : craving < 480 ? 2 : 3)), true);
        }
    }

    /** Смола: оседает только малая доля, и время от времени лёгкие чистятся. */
    private static void reduceTar(ServerPlayer sp, DoomedData d) {
        float tar = d.getLungTar();
        Float prev = LAST_TAR.get(sp.getUUID());
        if (prev != null && tar > prev) {
            tar = prev + (tar - prev) * TAR_KEPT;
        }
        if (sp.tickCount % (TAR_CLEAN_EVERY_SECONDS * 20) == 0) {
            tar = Math.max(0.0F, tar - TAR_CLEAN_AMOUNT);
        }
        if (tar != d.getLungTar()) {
            d.setLungTar(tar);
        }
        LAST_TAR.put(sp.getUUID(), tar);
    }

    // ================= боязнь темноты =================

    private static void fearOfDark(ServerPlayer sp, DoomedData d) {
        UUID id = sp.getUUID();
        if (!AddTraits.active(d, AddTrait.NYCTOPHOBIA) || sp.isSleeping() || d.isNapping()
            || sp.level().getMaxLocalRawBrightness(sp.blockPosition()) > DARK_LIGHT_LEVEL
            || isLight(sp.getMainHandItem()) || isLight(sp.getOffhandItem())) {
            DARK_SECONDS.remove(id);
            return;
        }
        int seconds = DARK_SECONDS.merge(id, 1, Integer::sum);
        if (seconds < DARK_GRACE_SECONDS) {
            return; // глаза ещё привыкают
        }
        if (d.getMood() > SOCIAL_MOOD_FLOOR) {
            d.addHappinessRaw(-DARK_DRAIN_PER_SECOND * (float) DoomedConfig.paceFactor());
        }
        d.setAdrenaline(Math.max(d.getAdrenaline(), Math.min(45.0F, seconds)));
        if (seconds == DARK_GRACE_SECONDS || seconds % 30 == 0) {
            sp.displayClientMessage(Component.translatable("doomed_traits_additions.dark." + sp.getRandom().nextInt(3)), true);
            SchizoManager.localSound(sp, "doomedmatu:heartthump", 0.7F, 0);
        }
    }

    private static boolean isLight(ItemStack stack) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (stack.isEmpty() || key == null) {
            return false;
        }
        String path = key.getPath();
        return path.contains("torch") || path.contains("lantern") || path.contains("flashlight")
            || path.endsWith("light") || path.contains("glowstone");
    }

    // ================= аура оптимиста =================

    private static void optimistAura(ServerPlayer sp, DoomedData d) {
        if (!(sp.level() instanceof ServerLevel level)) {
            return;
        }
        double maxSq = AURA_RADIUS * AURA_RADIUS;
        AABB box = sp.getBoundingBox().inflate(AURA_RADIUS);
        List<ServerPlayer> near = level.getEntitiesOfClass(
            ServerPlayer.class, box, p -> p != sp && p.isAlive() && !p.isSpectator() && p.distanceToSqr(sp) <= maxSq
        );
        boolean optimistNearby = false;
        for (ServerPlayer p : near) {
            if (DoomedDataUtil.get(p).map(pd -> pd.isActive() && AddTraits.active(pd, AddTrait.OPTIMIST)).orElse(false)) {
                optimistNearby = true;
                break;
            }
        }
        if (optimistNearby) {
            AddTraits.OPTIMIST_AURA.add(d);
        } else {
            AddTraits.OPTIMIST_AURA.remove(d);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LAST_TAR.remove(id);
        DARK_SECONDS.remove(id);
        SchizoManager.forget(id);
        FriendBridge.forget(id);
        Draft.forget(id);
        TraitSync.forget(id);
        DoctorView.forget(id);
        PettingManager.forget(id);
        BloodBath.forget(id);
    }
}
