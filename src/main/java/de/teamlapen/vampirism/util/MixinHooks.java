package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModEnchantments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class MixinHooks {
    public static float calculateVampireSlayerEnchantments(Entity entity, @NotNull ItemStack item) {
        if (!Helper.isVampire(entity)) return 0;
        Map<net.minecraft.world.item.enchantment.Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(item);
        if (!enchantments.containsKey(ModEnchantments.VAMPIRE_SLAYER)) return 0;
        return ((de.teamlapen.vampirism.items.enchantment.EnchantmentVampireSlayer) ModEnchantments.VAMPIRE_SLAYER).getDamageBonus(enchantments.get(ModEnchantments.VAMPIRE_SLAYER), VReference.VAMPIRE_CREATURE_ATTRIBUTE);
    }
}
