package de.teamlapen.vampirism.entity.minion.management;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Small Fabric-side compatibility helper for the vanilla/Forge mob combat callback. */
public final class MinionCombatHelper {
    private MinionCombatHelper() {
    }

    /** Mirrors Mob.maybeDisableShield, which is not exposed by the Fabric 1.20.1 mappings. */
    public static void maybeDisableShield(Mob attacker, Player player, ItemStack attackerWeapon, ItemStack playerWeapon) {
        if (!attackerWeapon.isEmpty() && !playerWeapon.isEmpty()
                && attackerWeapon.getItem() instanceof AxeItem && playerWeapon.is(Items.SHIELD)) {
            float chance = 0.25F + (float) net.minecraft.world.item.enchantment.EnchantmentHelper.getBlockEfficiency(attacker) * 0.05F;
            if (attacker.getRandom().nextFloat() < chance) {
                player.getCooldowns().addCooldown(Items.SHIELD, 100);
                attacker.level().broadcastEntityEvent(player, (byte) 30);
            }
        }
    }
}
