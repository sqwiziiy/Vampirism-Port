package de.teamlapen.vampirism.util;

import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.items.oil.EvasionOil;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Forge-equivalent Evasion Oil check at the post-absorption health-damage gate. */
public final class EvasionOilDamageHandler {
    private EvasionOilDamageHandler() {
    }

    /**
     * @return true when one equipped Evasion Oil charge successfully avoids the remaining health damage.
     */
    public static boolean tryEvade(LivingEntity victim, DamageSource source) {
        if (victim.level().isClientSide
                || !source.is(ModTags.DamageTypes.ENTITY_PHYSICAL)
                || source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return false;
        }

        Entity attacker = source.getEntity();
        for (ItemStack armorStack : victim.getArmorSlots()) {
            var appliedOil = OilUtils.getAppliedOil(armorStack);
            if (appliedOil.orElse(null) instanceof EvasionOil evasionOil) {
                float roll = attacker == null ? 1.0F : attacker.level().getRandom().nextFloat();
                if (evasionOil.evasionChance() > roll) {
                    evasionOil.reduceDuration(armorStack, evasionOil, evasionOil.getDurationReduction());
                    return true;
                }
            }
        }
        return false;
    }
}
