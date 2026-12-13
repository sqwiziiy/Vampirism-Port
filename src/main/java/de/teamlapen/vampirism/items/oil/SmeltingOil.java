package de.teamlapen.vampirism.items.oil;

import de.teamlapen.vampirism.api.items.oil.IToolOil;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Fabric port of Forge SmeltingOil.
 * An oil that can be applied to pickaxes, causing mined ores to auto-smelt.
 *
 * <p>The pickaxe applicability tag is interpreted by the pinned-Forge
 * {@code applicableOilPickaxeReverse} setting as either a blacklist or an allowlist.
 */
public class SmeltingOil extends ApplicableOil implements IToolOil {
    private static final boolean OIL_DEBUG = Boolean.getBoolean("vampirism.oilDebug");

    public SmeltingOil(int color, int maxDuration) {
        super(color, maxDuration);
    }

    @Override
    public boolean isCorrectTool(ItemStack stack) {
        return stack.getItem() instanceof PickaxeItem;
    }

    @Override
    public boolean isOilAllowedOnTool(ItemStack stack) {
        boolean valid = stack.is(ModTags.Items.APPLICABLE_OIL_PICKAXE)
                == VampirismConfig.BALANCE.itApplicableOilPickaxeReverse.get();
        if (OIL_DEBUG) {
            System.out.println("[VAMPIRISM OIL DEBUG] oil_tag_semantics_check tag=vampirism:applicable_oil/pickaxe mode=blacklist target=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()) + " result=" + (valid ? "valid" : "invalid"));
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
        tooltips.add(Component.translatable("oil.vampirism.smelt.desc").withStyle(ChatFormatting.GRAY));
    }
}
