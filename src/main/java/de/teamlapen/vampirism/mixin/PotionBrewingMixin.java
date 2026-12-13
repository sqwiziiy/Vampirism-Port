package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModPotions;
import de.teamlapen.vampirism.effects.VampirismPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PotionBrewing.class)
public class PotionBrewingMixin {

    @Inject(method = "isIngredient", at = @At("HEAD"), cancellable = true)
    private static void vampirism$allowGarlicBrewingIngredient(ItemStack ingredient, CallbackInfoReturnable<Boolean> cir) {
        if (ingredient.is(ModItems.ITEM_GARLIC)) {
            cir.setReturnValue(true);
            return;
        }

        if (ingredient.is(ModItems.PURE_SALT)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hasMix", at = @At("HEAD"), cancellable = true)
    private static void vampirism$hasCustomBrewingMix(ItemStack input, ItemStack ingredient, CallbackInfoReturnable<Boolean> cir) {
        if (input.isEmpty() || ingredient.isEmpty()) {
            return;
        }

        if (ingredient.is(ModItems.ITEM_GARLIC) && vampirism$isGarlicWaterInput(input)) {
            cir.setReturnValue(true);
            return;
        }

        if (ingredient.is(ModItems.PURE_SALT) && input.is(Items.POTION) && PotionUtils.getPotion(input) == Potions.WATER) {
            cir.setReturnValue(true);
            return;
        }

        if (ingredient.is(Items.GUNPOWDER) && vampirism$blocksBeneficialHunterSplashConversion(input)) {
            cir.setReturnValue(false);
            return;
        }

        if (ingredient.is(Items.GUNPOWDER)) {
            Item item = input.getItem();
            if (item == ModItems.HOLY_WATER_BOTTLE_NORMAL
                    || item == ModItems.HOLY_WATER_BOTTLE_ENHANCED
                    || item == ModItems.HOLY_WATER_BOTTLE_ULTIMATE) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "mix", at = @At("HEAD"), cancellable = true)
    private static void vampirism$mixCustomBrewing(ItemStack ingredient, ItemStack input, CallbackInfoReturnable<ItemStack> cir) {
        if (input.isEmpty() || ingredient.isEmpty()) {
            return;
        }

        if (ingredient.is(ModItems.ITEM_GARLIC) && vampirism$isGarlicWaterInput(input)) {
            cir.setReturnValue(PotionUtils.setPotion(new ItemStack(input.getItem()), ModPotions.GARLIC.get()));
            return;
        }

        if (ingredient.is(ModItems.PURE_SALT) && input.is(Items.POTION) && PotionUtils.getPotion(input) == Potions.WATER) {
            cir.setReturnValue(new ItemStack(ModItems.PURE_SALT_WATER));
            return;
        }

        if (ingredient.is(Items.GUNPOWDER) && vampirism$blocksBeneficialHunterSplashConversion(input)) {
            cir.setReturnValue(input);
            return;
        }

        if (ingredient.is(Items.GUNPOWDER)) {
            Item item = input.getItem();
            if (item == ModItems.HOLY_WATER_BOTTLE_NORMAL) {
                cir.setReturnValue(new ItemStack(ModItems.HOLY_WATER_SPLASH_BOTTLE_NORMAL));
                return;
            }
            if (item == ModItems.HOLY_WATER_BOTTLE_ENHANCED) {
                cir.setReturnValue(new ItemStack(ModItems.HOLY_WATER_SPLASH_BOTTLE_ENHANCED));
                return;
            }
            if (item == ModItems.HOLY_WATER_BOTTLE_ULTIMATE) {
                cir.setReturnValue(new ItemStack(ModItems.HOLY_WATER_SPLASH_BOTTLE_ULTIMATE));
            }
        }
    }

    private static boolean vampirism$isGarlicWaterInput(ItemStack input) {
        return (input.is(Items.POTION) || input.is(Items.SPLASH_POTION) || input.is(Items.LINGERING_POTION))
                && PotionUtils.getPotion(input) == Potions.WATER;
    }

    private static boolean vampirism$blocksBeneficialHunterSplashConversion(ItemStack input) {
        return input.is(Items.POTION)
                && VampirismPotion.isHunterPotion(input, true)
                .filter(VampirismPotion::hasBeneficialEffect)
                .isPresent();
    }
}
