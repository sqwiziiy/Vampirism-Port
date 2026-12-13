package de.teamlapen.vampirism.recipes;

import de.teamlapen.vampirism.api.items.ExtendedPotionMix;
import de.teamlapen.vampirism.api.items.IExtendedBrewingRecipeRegistry;
import net.minecraft.core.NonNullList;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionUtils;
import org.apache.commons.lang3.tuple.Triple;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Fabric implementation of the extended brewing API registry.
 */
public class ExtendedBrewingRecipeRegistry implements IExtendedBrewingRecipeRegistry {

    private final List<ExtendedPotionMix> conversionMixes = new ArrayList<>();

    @Override
    public void addMix(ExtendedPotionMix potionMix) {
        conversionMixes.add(potionMix);
    }

    @Override
    public void addMix(ExtendedPotionMix[] mixPredicate) {
        conversionMixes.addAll(Arrays.asList(mixPredicate));
    }

    @Override
    public boolean brewPotions(@NotNull NonNullList<ItemStack> inputs, @NotNull ItemStack ingredient,
                               @NotNull ItemStack extraIngredient, @NotNull IExtendedBrewingCapabilities capabilities,
                               int @NotNull [] inputIndexes, boolean onlyExtended) {
        boolean brewed = false;
        int useMain = 0;
        int useExtra = 0;
        for (int index : inputIndexes) {
            Optional<Triple<ItemStack, Integer, Integer>> output =
                    getOutput(inputs.get(index), ingredient, extraIngredient, capabilities, onlyExtended);
            if (output.isPresent()) {
                Triple<ItemStack, Integer, Integer> triple = output.get();
                inputs.set(index, triple.getLeft());
                useMain = Math.max(useMain, triple.getMiddle());
                useExtra = Math.max(useExtra, triple.getRight());
                brewed = true;
            }
        }
        ingredient.shrink(useMain);
        extraIngredient.shrink(useExtra);
        return brewed;
    }

    @Override
    public boolean canBrew(@NotNull NonNullList<ItemStack> inputs, @NotNull ItemStack ingredient,
                           @NotNull ItemStack extraIngredient, @NotNull IExtendedBrewingCapabilities capabilities,
                           int @NotNull [] inputIndexes) {
        if (ingredient.isEmpty()) return false;
        for (int index : inputIndexes) {
            if (hasOutput(inputs.get(index), ingredient, extraIngredient, capabilities)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public @NotNull Optional<Triple<ItemStack, Integer, Integer>> getOutput(@NotNull ItemStack bottle,
                                                                            @NotNull ItemStack ingredient,
                                                                            @NotNull ItemStack extraIngredient,
                                                                            @NotNull IExtendedBrewingCapabilities capabilities,
                                                                            boolean onlyExtended) {
        if (bottle.isEmpty() || bottle.getCount() != 1 || ingredient.isEmpty()) {
            return Optional.empty();
        }
        Potion potion = PotionUtils.getPotion(bottle);
        if (bottle.getItem() instanceof ThrowablePotionItem
                && potion.getEffects().stream().anyMatch(effect -> effect.getEffect().getCategory() == MobEffectCategory.BENEFICIAL)) {
            return Optional.empty();
        }

        Item item = bottle.getItem();
        List<ExtendedPotionMix> possibleResults = new ArrayList<>();
        for (ExtendedPotionMix mix : conversionMixes) {
            if (mix.input.get() == potion
                    && mix.reagent1.filter(reagent -> reagent.test(ingredient)).isPresent()
                    && ingredient.getCount() >= mix.reagent1Count
                    && (mix.reagent2Count <= 0
                    || (mix.reagent2.filter(reagent -> reagent.test(extraIngredient)).isPresent()
                    && extraIngredient.getCount() >= mix.reagent2Count))
                    && mix.canBrew(capabilities)) {
                possibleResults.add(mix);
            }
        }
        if (!possibleResults.isEmpty()) {
            possibleResults.sort((mix1, mix2) ->
                    mix1.efficient ? (mix2.efficient ? 0 : -1) : (mix2.efficient ? 1 : 0));
            ExtendedPotionMix mix = possibleResults.get(0);
            return Optional.of(Triple.of(PotionUtils.setPotion(new ItemStack(item), mix.output.get()),
                    mix.reagent1Count, mix.reagent2Count));
        }

        if (onlyExtended || !PotionBrewing.hasMix(bottle, ingredient)) {
            return Optional.empty();
        }
        return Optional.of(Triple.of(PotionBrewing.mix(ingredient, bottle), 1, 0));
    }

    @Override
    public @NotNull List<ExtendedPotionMix> getPotionMixes() {
        return Collections.unmodifiableList(conversionMixes);
    }

    @Override
    public boolean hasOutput(@NotNull ItemStack input, @NotNull ItemStack ingredient,
                             @NotNull ItemStack extraIngredient, @NotNull IExtendedBrewingCapabilities capabilities) {
        return getOutput(input, ingredient, extraIngredient, capabilities, false).isPresent();
    }

    @Override
    public boolean isValidExtraIngredient(@NotNull ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (ExtendedPotionMix mix : conversionMixes) {
            if (mix.reagent2.filter(reagent -> reagent.test(stack)).isPresent()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isValidIngredient(@NotNull ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (ExtendedPotionMix mix : conversionMixes) {
            if (mix.reagent1.filter(reagent -> reagent.test(stack)).isPresent()) {
                return true;
            }
        }
        return PotionBrewing.isIngredient(stack);
    }

    @Override
    public boolean isValidInput(@NotNull ItemStack stack) {
        if (stack.getCount() != 1) return false;
        Item item = stack.getItem();
        return item == Items.POTION
                || item == Items.SPLASH_POTION
                || item == Items.LINGERING_POTION
                || item == Items.GLASS_BOTTLE
                || PotionBrewing.isIngredient(stack);
    }
}
