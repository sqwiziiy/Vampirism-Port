package de.teamlapen.vampirism.items.crossbow;

import de.teamlapen.vampirism.core.ModEnchantments;
import de.teamlapen.vampirism.items.CrossbowArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.util.RandomSource;

/** Shared server-side decision for retaining arrows with Arrow Frugality. */
final class ArrowFrugalityPolicy {
    private ArrowFrugalityPolicy() {
    }

    static boolean shouldRetain(ItemStack crossbow, int firedProjectileCount, RandomSource random) {
        int level = EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.CROSSBOW_FRUGALITY, crossbow);
        if (level <= 0 || firedProjectileCount <= 0 || crossbow.isEmpty()) {
            return false;
        }

        int maximumDamage = crossbow.getMaxDamage();
        if (maximumDamage > 0 && (long) crossbow.getDamageValue() + firedProjectileCount >= maximumDamage) {
            return false;
        }

        return random.nextInt(Math.max(2, 4 - level)) == 0;
    }

    static boolean hasStricterSpecialArrowPickupRule(ItemStack projectileStack) {
        return projectileStack.getItem() instanceof CrossbowArrowItem arrow
                && arrow.getType() != CrossbowArrowItem.EnumArrowType.NORMAL;
    }
}
