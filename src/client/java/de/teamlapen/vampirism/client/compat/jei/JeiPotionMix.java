package de.teamlapen.vampirism.client.compat.jei;

import de.teamlapen.vampirism.api.items.ExtendedPotionMix;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/** Display projection of a live Vampirism brewing declaration. */
public final class JeiPotionMix {
    private final ExtendedPotionMix original;
    private final ItemStack potionInput;
    private final List<ItemStack> reagent1;
    private final List<ItemStack> reagent2;
    private final ItemStack potionOutput;

    private JeiPotionMix(ExtendedPotionMix original, ItemStack potionInput, List<ItemStack> reagent1,
                         List<ItemStack> reagent2, ItemStack potionOutput) {
        this.original = original;
        this.potionInput = potionInput;
        this.reagent1 = reagent1;
        this.reagent2 = reagent2;
        this.potionOutput = potionOutput;
    }

    public static Collection<JeiPotionMix> createFromMix(ExtendedPotionMix mix) {
        List<ItemStack> first = mix.reagent1.stream().flatMap(ingredient -> Arrays.stream(ingredient.getItems()))
                .map(ItemStack::copy).peek(stack -> stack.setCount(mix.reagent1Count)).filter(stack -> !stack.isEmpty()).collect(Collectors.toList());
        List<ItemStack> second = mix.reagent2.stream().flatMap(ingredient -> Arrays.stream(ingredient.getItems()))
                .map(ItemStack::copy).peek(stack -> stack.setCount(mix.reagent2Count)).filter(stack -> !stack.isEmpty()).collect(Collectors.toList());
        List<JeiPotionMix> result = new ArrayList<>(3);
        result.add(create(mix, Items.POTION, first, second));
        if (mix.output.get().getEffects().stream().noneMatch(effect -> effect.getEffect().getCategory() != MobEffectCategory.HARMFUL)) {
            result.add(create(mix, Items.LINGERING_POTION, first, second));
            result.add(create(mix, Items.SPLASH_POTION, first, second));
        }
        return result;
    }

    private static JeiPotionMix create(ExtendedPotionMix mix, Item base, List<ItemStack> first, List<ItemStack> second) {
        Potion input = mix.input.get();
        Potion output = mix.output.get();
        return new JeiPotionMix(mix, PotionUtils.setPotion(new ItemStack(base), input), first, second,
                PotionUtils.setPotion(new ItemStack(base), output));
    }

    public ExtendedPotionMix getOriginal() { return original; }
    public ItemStack getPotionInput() { return potionInput; }
    public List<ItemStack> getReagent1() { return reagent1; }
    public List<ItemStack> getReagent2() { return reagent2; }
    public ItemStack getPotionOutput() { return potionOutput; }
}
