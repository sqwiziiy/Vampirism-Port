package de.teamlapen.vampirism.items.oil;

import de.teamlapen.vampirism.api.items.oil.IArmorOil;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Fabric port of Forge EvasionOil.
 * An oil that can be applied to armor, providing a small evasion chance per hit.
 *
 * <p>The armor applicability tag is interpreted by the pinned-Forge
 * {@code applicableOilArmorReverse} setting as either a blacklist or an allowlist.
 */
public class EvasionOil extends ApplicableOil implements IArmorOil {
    private static final boolean OIL_DEBUG = Boolean.getBoolean("vampirism.oilDebug");

    public EvasionOil(int color, int maxDuration) {
        super(color, maxDuration);
    }

    @Override
    public boolean canBeApplied(@NotNull ItemStack stack) {
        boolean valid = stack.getItem() instanceof ArmorItem
                && stack.is(ModTags.Items.APPLICABLE_OIL_ARMOR) == VampirismConfig.BALANCE.itApplicableOilArmorReverse.get();
        if (OIL_DEBUG) {
            System.out.println("[VAMPIRISM OIL DEBUG] oil_tag_semantics_check tag=vampirism:applicable_oil/armor mode=blacklist target=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " result=" + (valid ? "valid" : "invalid"));
        }
        return valid;
    }

    @Override
    public boolean hasDuration() {
        return true;
    }

    @Override
    public int getDurationReduction() {
        return 1;
    }

    @Override
    public void getDescription(ItemStack stack, @NotNull List<Component> tooltips) {
        tooltips.add(Component.translatable("oil.vampirism.evasion.desc").withStyle(ChatFormatting.GRAY));
    }

    /**
     * The evasion chance per hit per armor item.
     */
    public float evasionChance() {
        return 0.01f;
    }
}
