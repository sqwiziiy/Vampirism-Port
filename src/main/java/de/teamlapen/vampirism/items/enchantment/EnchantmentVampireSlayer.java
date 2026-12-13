package de.teamlapen.vampirism.items.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.DamageEnchantment;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import org.jetbrains.annotations.NotNull;

public class EnchantmentVampireSlayer extends Enchantment {
    public EnchantmentVampireSlayer(@NotNull Rarity rarityIn) {
        super(rarityIn, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
    }

    @Override
    public int getMaxLevel() {
        return 5;
    }

    @Override
    public boolean checkCompatibility(@NotNull Enchantment ench) {
        return super.checkCompatibility(ench) && !(ench instanceof DamageEnchantment);
    }

    @Override
    public int getMaxCost(int enchantmentLevel) {
        return getMinCost(enchantmentLevel) + 20;
    }

    @Override
    public int getMinCost(int enchantmentLevel) {
        return 3 + (enchantmentLevel - 1) * 10;
    }

    @Override
    public String getDescriptionId() {
        return "enchantment.vampirism.vampire_slayer";
    }

    public float getDamageBonus(int level, net.minecraft.world.entity.MobType creatureType) {
        return creatureType == net.minecraft.world.entity.MobType.UNDEFINED ? 0.0F : (float)level * 2.5F;
    }
}
