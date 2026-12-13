package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.items.IItemWithTier;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModItems;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class HeartStrikerItem extends VampirismVampireSwordItem implements IItemWithTier {

    public static final VampireSwordMaterial NORMAL = new VampireSwordMaterial(
            TIER.NORMAL, 2, 500, -3.9F, 2.0F, 14,
            () -> Ingredient.of(ModItems.BLOOD_INFUSED_IRON_INGOT), 1.05F);
    public static final VampireSwordMaterial ENHANCED = new VampireSwordMaterial(
            TIER.ENHANCED, 2, 1750, -3.9F, 4.0F, 14,
            () -> Ingredient.of(ModItems.BLOOD_INFUSED_ENHANCED_IRON_INGOT), 1.20F);
    public static final VampireSwordMaterial ULTIMATE = new VampireSwordMaterial(
            TIER.ULTIMATE, 2, 2500, -3.9F, 6.0F, 14,
            () -> Ingredient.of(ModItems.BLOOD_INFUSED_ENHANCED_IRON_INGOT), 1.35F);

    private final @NotNull TIER tier;

    public HeartStrikerItem(@NotNull VampireSwordMaterial material) {
        super(material, 3, new Properties());
        this.tier = material.getTier();
    }

    @Environment(EnvType.CLIENT)
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        addTierInformation(tooltip);
        super.appendHoverText(stack, level, tooltip, flag);
    }

    @Override
    public TIER getVampirismTier() {
        return tier;
    }

    @Override
    protected float getChargeUsage() {
        return (float) ((VampirismConfig.BALANCE.vampireSwordBloodUsageFactor.get() / 100F)
                * (getVampirismTier().ordinal() + 2) / 2F);
    }

    @Override
    protected float getChargingFactor(ItemStack stack) {
        return (float) (VampirismConfig.BALANCE.vampireSwordChargingFactor.get()
                * 2F / (getVampirismTier().ordinal() + 2F));
    }
}
