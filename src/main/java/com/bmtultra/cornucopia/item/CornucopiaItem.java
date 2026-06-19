package com.bmtultra.cornucopia.item;

import com.bmtultra.cornucopia.enchantment.ModEnchantments;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.BundleTooltip;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public class CornucopiaItem extends Item {
    private static final int BAR_COLOR = Mth.color(0.4F, 0.4F, 1.0F);
    private static final int ITEM_NAME_COLOR = Mth.color(0.133f, 0.545f, 0.133f);
    private static final int BASE_MAX_WEIGHT = 128;
    private static final int BASE_USE_DURATION = 40;

    private record FoodChoice(ItemStack stack, int index) {}

    public CornucopiaItem(Properties properties) {
        super(properties);
    }

    // --- Enchantment-driven dynamic values ---

    public static int getMaxWeight(ItemStack stack) {
        int level = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.DEEP_POCKETS.get(), stack);
        return BASE_MAX_WEIGHT + level * 64; // Each level adds a full stack of capacity
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack) {
        int level = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.QUICK_EAT.get(), stack);
        int reduction = level * 8; // Each level reduces time by 0.4s (8 ticks)
        return Math.max(1, BASE_USE_DURATION - reduction);
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        return Component.translatable(super.getName(stack).getString()).withStyle(style -> style.withColor(ITEM_NAME_COLOR));
    }

    private static Optional<FoodChoice> findBestFoodToEat(ItemStack cornucopia, Player player) {
        List<ItemStack> contents = getContents(cornucopia).toList();
        if (contents.isEmpty()) {
            return Optional.empty();
        }

        FoodData foodData = player.getFoodData();
        final int currentFoodLevel = foodData.getFoodLevel();

        FoodChoice alwaysEatCandidate = null;

        // Hunger-filling candidates
        FoodChoice bestUnderfillCandidate = null;
        int bestUnderfillNutrition = -1; // Higher is better
        FoodChoice bestOverfillCandidate = null;
        int bestOverfillWaste = Integer.MAX_VALUE; // Lower is better (waste = nutrition - needed)
        float bestOverfillSaturationGain = -1.0f; // Tie-breaker: higher is better

        // Saturation-filling candidates
        FoodChoice saturationFitCandidate = null;
        float bestSaturationGain = -1.0f; // Higher is better

        // Single pass: evaluate every item against all scenarios
        for (int i = 0; i < contents.size(); i++) {
            ItemStack stack = contents.get(i);
            FoodProperties props = stack.getFoodProperties(player);
            if (props == null) continue;

            // Scenario 1: Always-eatable foods (for effects). We only need the first one.
            if (props.canAlwaysEat() && alwaysEatCandidate == null) {
                alwaysEatCandidate = new FoodChoice(stack, i);
            }

            // Scenario 2: Filling hunger (if needed)
            if (currentFoodLevel < 20) {
                int needed = 20 - currentFoodLevel;
                int nutrition = props.getNutrition();

                if (nutrition >= needed) {
                    // This food can fill the hunger bar. Check for the best fit.
                    int waste = nutrition - needed;
                    float potentialSaturation = props.getNutrition() * props.getSaturationModifier() * 2.0F;
                    boolean saturationIsSafe = foodData.getSaturationLevel() + potentialSaturation <= 20.0F;

                    // Priority 1: Less waste is always better.
                    if (waste < bestOverfillWaste) {
                        bestOverfillWaste = waste;
                        bestOverfillCandidate = new FoodChoice(stack, i);
                        bestOverfillSaturationGain = saturationIsSafe ? potentialSaturation : -1f;
                    } 
                    // Priority 2: If waste is identical, use saturation as a tie-breaker.
                    else if (waste == bestOverfillWaste) {
                        if (saturationIsSafe && potentialSaturation > bestOverfillSaturationGain) {
                            bestOverfillCandidate = new FoodChoice(stack, i);
                            bestOverfillSaturationGain = potentialSaturation;
                        }
                    }
                } else {
                    // This food cannot fill the hunger bar. Find the one with the most nutrition.
                    if (nutrition > bestUnderfillNutrition) {
                        bestUnderfillNutrition = nutrition;
                        bestUnderfillCandidate = new FoodChoice(stack, i);
                    }
                }
            }

            // Scenario 3: Maximizing saturation (if hunger is full)
            if (currentFoodLevel >= 20) {
                float potentialSaturation = props.getNutrition() * props.getSaturationModifier() * 2.0F;
                if (foodData.getSaturationLevel() + potentialSaturation <= 20.0F) {
                    if (potentialSaturation > bestSaturationGain) {
                        bestSaturationGain = potentialSaturation;
                        saturationFitCandidate = new FoodChoice(stack, i);
                    }
                }
            }
        }

        // Priority 1: Filling hunger if needed.
        if (currentFoodLevel < 20) {
            if (bestOverfillCandidate != null) return Optional.of(bestOverfillCandidate);
            if (bestUnderfillCandidate != null) return Optional.of(bestUnderfillCandidate);
            if (alwaysEatCandidate != null) return Optional.of(alwaysEatCandidate);
        }

        // Priority 2: Player is full. Try to use special food or boost saturation.
        if (currentFoodLevel >= 20) {
            if (alwaysEatCandidate != null) return Optional.of(alwaysEatCandidate);
            if (saturationFitCandidate != null) return Optional.of(saturationFitCandidate);
        }

        return Optional.empty();
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level pLevel, Player pPlayer, @NotNull InteractionHand pUsedHand) {
        ItemStack cornucopia = pPlayer.getItemInHand(pUsedHand);
        if (findBestFoodToEat(cornucopia, pPlayer).isPresent()) {
            pPlayer.startUsingItem(pUsedHand);
            return InteractionResultHolder.consume(cornucopia);
        }
        return InteractionResultHolder.fail(cornucopia);
    }

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity livingEntity) {
        if (!(livingEntity instanceof Player player)) return stack;

        Optional<FoodChoice> foodChoiceOpt = findBestFoodToEat(stack, player);
        if (foodChoiceOpt.isEmpty()) return stack;

        FoodChoice foodChoice = foodChoiceOpt.get();
        ItemStack originalFoodStack = foodChoice.stack();

        ItemStack singleItemToConsume = originalFoodStack.copy();
        singleItemToConsume.setCount(1);

        ItemStack consumptionResult = singleItemToConsume.getItem().finishUsingItem(singleItemToConsume, level, livingEntity);
        if (player.isCreative()) {
            singleItemToConsume.setCount(0);
        }

        removeOneItem(stack, foodChoice.index());

        if (!consumptionResult.isEmpty()) {
            if (!player.getInventory().add(consumptionResult)) {
                player.drop(consumptionResult, false);
            }
        }

        return stack;
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.EAT; // Always use the eat animation
    }

    // --- Storage and Utility Methods ---

    public static float getWeightDisplay(ItemStack stack) {
        return (float) getContentWeight(stack) / getMaxWeight(stack);
    }

    private static int add(ItemStack bundleStack, ItemStack insertedStack) {
        if (insertedStack.isEmpty() || !insertedStack.getItem().canFitInsideContainerItems()) return 0;

        CompoundTag tag = bundleStack.getOrCreateTag();
        if (!tag.contains("Items")) {
            tag.put("Items", new ListTag());
        }

        int maxWeight = getMaxWeight(bundleStack);
        int currentWeight = getContentWeight(bundleStack);
        int insertedWeight = getWeight(insertedStack);
        int remainingWeight = maxWeight - currentWeight;
        
        if (remainingWeight < insertedWeight) return 0;

        ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
        
        int totalAdded = 0;
        ItemStack remainder = insertedStack.copy();
        
        while (!remainder.isEmpty() && remainingWeight >= insertedWeight) {
            Optional<CompoundTag> matchingTag = getMatchingItem(remainder, items);
            if (matchingTag.isEmpty()) {
                int stackSize = Math.min(remainder.getCount(), remainder.getMaxStackSize());
                int weightNeeded = stackSize * insertedWeight;
                
                if (weightNeeded > remainingWeight) {
                    stackSize = remainingWeight / insertedWeight;
                    if (stackSize == 0) break;
                }
                
                ItemStack newStack = remainder.copyWithCount(stackSize);
                items.add(0, newStack.save(new CompoundTag()));
                remainder.shrink(stackSize);
                totalAdded += stackSize;
                remainingWeight -= stackSize * insertedWeight;
            } else {
                CompoundTag existingTag = matchingTag.get();
                ItemStack existingStack = ItemStack.of(existingTag);
                
                int canAdd = Math.min(remainder.getCount(), existingStack.getMaxStackSize() - existingStack.getCount());
                int weightNeeded = canAdd * insertedWeight;
                
                if (weightNeeded > remainingWeight) {
                    canAdd = remainingWeight / insertedWeight;
                    if (canAdd == 0) break;
                }
                
                existingStack.grow(canAdd);
                existingStack.save(existingTag);
                items.remove(existingTag);
                items.add(0, existingTag);
                
                remainder.shrink(canAdd);
                totalAdded += canAdd;
                remainingWeight -= canAdd * insertedWeight;
            }
        }

        return totalAdded;
    }

    private static Optional<CompoundTag> getMatchingItem(ItemStack pStack, ListTag pList) {
        return pList.stream()
                .filter(CompoundTag.class::isInstance)
                .map(CompoundTag.class::cast)
                .filter(tag -> {
                    ItemStack stack = ItemStack.of(tag);
                    return ItemStack.isSameItemSameTags(stack, pStack) && stack.getCount() < stack.getMaxStackSize();
                })
                .findFirst();
    }

    private static int getWeight(ItemStack pStack) {
        return 64 / pStack.getMaxStackSize();
    }

    private static int getContentWeight(ItemStack pStack) {
        return getContents(pStack).mapToInt(stack -> getWeight(stack) * stack.getCount()).sum();
    }

    private static Optional<ItemStack> removeOneStack(ItemStack pStack) {
        CompoundTag tag = pStack.getTag();
        if (tag == null || !tag.contains("Items")) return Optional.empty();

        ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
        if (items.isEmpty()) return Optional.empty();

        ItemStack stack = ItemStack.of(items.getCompound(0));
        items.remove(0);
        if (items.isEmpty()) {
            pStack.removeTagKey("Items");
        }
        return Optional.of(stack);
    }

    private static void removeOneItem(ItemStack pStack, int index) {
        CompoundTag tag = pStack.getTag();
        if (tag == null || !tag.contains("Items")) return;

        ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
        if (index < 0 || index >= items.size()) return;

        CompoundTag itemTag = items.getCompound(index);
        ItemStack itemStack = ItemStack.of(itemTag);
        itemStack.shrink(1);

        if (itemStack.isEmpty()) {
            items.remove(index);
        } else {
            items.set(index, itemStack.save(new CompoundTag()));
        }

        if (items.isEmpty()) {
            pStack.removeTagKey("Items");
        }
    }

    private static Stream<ItemStack> getContents(ItemStack pStack) {
        CompoundTag tag = pStack.getTag();
        if (tag == null) return Stream.empty();
        ListTag listTag = tag.getList("Items", Tag.TAG_COMPOUND);
        return listTag.stream().map(CompoundTag.class::cast).map(ItemStack::of);
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack pStack, @NotNull Slot pSlot, @NotNull ClickAction pAction, @NotNull Player pPlayer) {
        if (pStack.getCount() != 1 || pAction != ClickAction.SECONDARY) return false;

        ItemStack otherStack = pSlot.getItem();
        if (otherStack.isEmpty()) {
            playRemoveOneSound(pPlayer);
            removeOneStack(pStack).ifPresent(pSlot::safeInsert);
        } else if (otherStack.isEdible()) {
            int added = add(pStack, otherStack);
            if (added > 0) {
                pSlot.safeTake(added, Integer.MAX_VALUE, pPlayer);
                playInsertSound(pPlayer);
            }
        }
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack pStack, @NotNull ItemStack pOther, @NotNull Slot pSlot, @NotNull ClickAction pAction, @NotNull Player pPlayer, @NotNull SlotAccess pAccess) {
        if (pStack.getCount() != 1 || pAction != ClickAction.SECONDARY || !pSlot.allowModification(pPlayer)) return false;

        if (pOther.isEmpty()) {
            removeOneStack(pStack).ifPresent(itemStack -> {
                playRemoveOneSound(pPlayer);
                pAccess.set(itemStack);
            });
        } else if (pOther.isEdible()) {
            int added = add(pStack, pOther);
            if (added > 0) {
                playInsertSound(pPlayer);
                pOther.shrink(added);
            }
        }
        return true;
    }

    @Override
    public void appendHoverText(@NotNull ItemStack pStack, Level pLevel, List<Component> pTooltipComponents, @NotNull TooltipFlag pIsAdvanced) {
        pTooltipComponents.add(Component.translatable("item.minecraft.bundle.fullness", getContentWeight(pStack), getMaxWeight(pStack)).withStyle(ChatFormatting.GRAY));
        if (Screen.hasShiftDown()) {
            pTooltipComponents.add(Component.translatable("item.cornucopia.description").withStyle(style -> style.withColor(ITEM_NAME_COLOR)));
        }
    }

    @Override
    public boolean isBarVisible(@NotNull ItemStack pStack) {
        return getContentWeight(pStack) > 0;
    }

    @Override
    public int getBarWidth(@NotNull ItemStack pStack) {
        return Math.min(1 + 12 * getContentWeight(pStack) / getMaxWeight(pStack), 13);
    }

    @Override
    public int getBarColor(@NotNull ItemStack pStack) {
        return BAR_COLOR;
    }

    @Override
    public @NotNull Optional<TooltipComponent> getTooltipImage(@NotNull ItemStack pStack) {
        NonNullList<ItemStack> nonnulllist = NonNullList.create();
        getContents(pStack).forEach(nonnulllist::add);
        return Optional.of(new BundleTooltip(nonnulllist, getContentWeight(pStack)));
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    private void playRemoveOneSound(Entity pEntity) {
        pEntity.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + pEntity.level().getRandom().nextFloat() * 0.4F);
    }

    private void playInsertSound(Entity pEntity) {
        pEntity.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + pEntity.level().getRandom().nextFloat() * 0.4F);
    }

    @Override
    public boolean isEnchantable(@NotNull ItemStack pStack) {
        return true;
    }
}