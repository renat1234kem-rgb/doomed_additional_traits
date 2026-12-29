package com.deceasedcraft.doomedtraits.client;

import com.deceasedcraft.doomedtraits.AddTrait;
import com.deceasedcraft.doomedtraits.DoomedTraitsAdditions;
import com.deceasedcraft.doomedtraits.server.FoodClassifier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Подсказка на еде для Непереносимости лактозы и Вегетарианца: видно, что есть нельзя, ещё до того как съел. */
@Mod.EventBusSubscriber(modid = DoomedTraitsAdditions.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class FoodTooltips {
    private FoodTooltips() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        Level level = Minecraft.getInstance().level;
        ItemStack stack = event.getItemStack();
        if (level == null || !FoodClassifier.isConsumable(stack)) {
            return;
        }
        if (ClientTraits.has(AddTrait.LACTOSE_INTOLERANCE) && FoodClassifier.isDairy(stack, level)) {
            event.getToolTip().add(Component.translatable("doomed_traits_additions.tooltip.dairy").withStyle(ChatFormatting.RED));
        }
        if (ClientTraits.has(AddTrait.VEGETARIAN) && FoodClassifier.isMeat(stack)) {
            event.getToolTip().add(Component.translatable("doomed_traits_additions.tooltip.meat").withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent
    public static void onRecipes(RecipesUpdatedEvent event) {
        FoodClassifier.clearRecipeCache();
    }
}
