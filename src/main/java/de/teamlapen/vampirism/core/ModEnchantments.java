package de.teamlapen.vampirism.core;

import de.teamlapen.vampirism.items.enchantment.EnchantmentArrowFrugality;
import de.teamlapen.vampirism.items.enchantment.EnchantmentVampireSlayer;
import de.teamlapen.vampirism.REFERENCE;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Enchantment registration for Vampirism Fabric Port.
 */
public final class ModEnchantments {

    public static final Enchantment CROSSBOW_FRUGALITY = register("crossbowfrugality", new EnchantmentArrowFrugality(Enchantment.Rarity.VERY_RARE));
    public static final Enchantment VAMPIRE_SLAYER = register("vampireslayer", new EnchantmentVampireSlayer(Enchantment.Rarity.UNCOMMON));

    private static Enchantment register(String id, Enchantment enchantment) {
        return Registry.register(BuiltInRegistries.ENCHANTMENT, new ResourceLocation(REFERENCE.MODID, id), enchantment);
    }

    public static void register() {
        // Force class loading
    }

    private ModEnchantments() {}
}
