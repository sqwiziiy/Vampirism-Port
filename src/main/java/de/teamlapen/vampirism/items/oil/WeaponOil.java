package de.teamlapen.vampirism.items.oil;

import de.teamlapen.vampirism.api.items.oil.IWeaponOil;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import org.jetbrains.annotations.NotNull;

/**
 * Fabric port of Forge WeaponOil.
 * Base class for oils that can be applied to weapons.
 */
public class WeaponOil extends ApplicableOil implements IWeaponOil {
    private static final boolean OIL_DEBUG = Boolean.getBoolean("vampirism.oilDebug");

    public WeaponOil(int color, int maxDuration) {
        super(color, maxDuration);
    }

    public boolean canBeApplied(@NotNull ItemStack stack) {
        boolean valid = stack.getItem() instanceof SwordItem
                && stack.is(ModTags.Items.APPLICABLE_OIL_SWORD) == VampirismConfig.BALANCE.itApplicableOilSwordReverse.get();
        if (OIL_DEBUG) {
            System.out.println("[VAMPIRISM OIL DEBUG] oil_tag_semantics_check tag=vampirism:applicable_oil/sword mode=blacklist target=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " result=" + (valid ? "valid" : "invalid"));
        }
        return valid;
    }

    @Override
    public float onHit(ItemStack stack, float amount, IWeaponOil oil, LivingEntity target, LivingEntity source) {
        return 0;
    }

    @Override
    public float onDamage(ItemStack stack, float amount, IWeaponOil oil, LivingEntity target, LivingEntity source) {
        return 0;
    }

    @Override
    public int getDurationReduction() {
        return 1;
    }
}
