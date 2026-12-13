package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.items.ArmorOfSwiftnessItem;
import de.teamlapen.vampirism.items.HunterCoatItem;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ArmorDamageHandler {
    private ArmorDamageHandler() {
    }

    public static float modifyPlayerDamage(Player player, DamageSource source, float amount) {
        if (amount <= 0.0F || source.is(DamageTypeTags.WITCH_RESISTANT_TO) || source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return amount;
        }

        float modified = amount;
        if (Helper.isVampire(player)) {
            float levelRatio = VampirePlayer.getOpt(player)
                    .map(vampire -> vampire.getMaxLevel() > 0 ? (float) vampire.getLevel() / (float) vampire.getMaxLevel() : 0.0F)
                    .orElse(0.0F);
            modified *= 1.0F - 0.2F * levelRatio;
        }

        if (Helper.isHunter(player)) {
            float swiftnessChance = 0.0F;
            for (ItemStack armorStack : player.getArmorSlots()) {
                if (armorStack.getItem() instanceof ArmorOfSwiftnessItem || armorStack.is(ModTags.Items.ARMOR_OF_SWIFTNESS)) {
                    swiftnessChance += 0.025F;
                }
            }
            if (swiftnessChance == 0.1F) {
                swiftnessChance = 0.2F;
            }
            if (swiftnessChance > 0.0F && player.getRandom().nextFloat() < swiftnessChance) {
                return 0.0F;
            }

            if (source.getEntity() != null && !Helper.isHunter(source.getEntity())) {
                float coatReduction = 0.0F;
                for (ItemStack armorStack : player.getArmorSlots()) {
                    if (armorStack.getItem() instanceof HunterCoatItem || armorStack.is(ModTags.Items.HUNTER_COAT)) {
                        coatReduction += 0.025F;
                    }
                }
                if (coatReduction == 0.1F) {
                    coatReduction = 0.2F;
                }
                modified *= 1.0F - coatReduction;
            }
        }

        return Math.max(0.0F, modified);
    }
}
