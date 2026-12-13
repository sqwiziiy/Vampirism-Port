package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.items.IItemWithTier;
import de.teamlapen.vampirism.util.ArmorMaterial;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;

public class HunterCoatItem extends VampirismHunterArmorItem implements IItemWithTier {
    public static final ArmorMaterial.Tiered NORMAL = new ArmorMaterial.Tiered(
            "vampirism:hunter_coat", TIER.NORMAL, 17, ArmorMaterial.createReduction(3, 6, 5, 3),
            10, SoundEvents.ARMOR_EQUIP_IRON, 2, 0, () -> Ingredient.of(Items.IRON_INGOT));
    public static final ArmorMaterial.Tiered ENHANCED = new ArmorMaterial.Tiered(
            "vampirism:hunter_coat_enhanced", TIER.ENHANCED, 25, ArmorMaterial.createReduction(4, 8, 6, 4),
            10, SoundEvents.ARMOR_EQUIP_IRON, 2, 0, () -> Ingredient.of(Items.IRON_INGOT));
    public static final ArmorMaterial.Tiered ULTIMATE = new ArmorMaterial.Tiered(
            "vampirism:hunter_coat_ultimate", TIER.ULTIMATE, 33, ArmorMaterial.createReduction(4, 9, 9, 4),
            10, SoundEvents.ARMOR_EQUIP_IRON, 2, 0, () -> Ingredient.of(Items.DIAMOND));

    private final @NotNull TIER tier;

    public HunterCoatItem(@NotNull ArmorItem.Type type, @NotNull ArmorMaterial.Tiered material) {
        super(material, type, new Item.Properties(), new HashMap<>());
        this.tier = material.getTier();
    }

    @Nullable
    public static TIER isFullyEquipped(@NotNull Player player) {
        int minLevel = Integer.MAX_VALUE;
        for (ItemStack stack : player.getInventory().armor) {
            if (stack.isEmpty() || !(stack.getItem() instanceof HunterCoatItem coat)) {
                return null;
            }
            minLevel = Math.min(minLevel, coat.getVampirismTier().ordinal());
        }
        return IItemWithTier.TIER.values()[minLevel];
    }

    @Override
    public TIER getVampirismTier() {
        return tier;
    }

    @Environment(EnvType.CLIENT)
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip,
                                @NotNull TooltipFlag flag) {
        addTierInformation(tooltip);
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
