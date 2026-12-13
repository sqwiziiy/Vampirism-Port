package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.items.IItemWithTier;
import de.teamlapen.vampirism.util.ArmorMaterial;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Tuple;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public class ArmorOfSwiftnessItem extends VampirismHunterArmorItem implements IItemWithTier, DyeableLeatherItem {
    public static final SwiftnessArmorMaterial NORMAL = new SwiftnessArmorMaterial(
            "vampirism:armor_of_swiftness_normal", TIER.NORMAL, 15, ArmorMaterial.createReduction(1, 3, 2, 1),
            12, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, () -> Ingredient.of(Items.LEATHER), 0.035F);
    public static final SwiftnessArmorMaterial ENHANCED = new SwiftnessArmorMaterial(
            "vampirism:armor_of_swiftness_enhanced", TIER.ENHANCED, 20, ArmorMaterial.createReduction(2, 6, 5, 2),
            12, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, () -> Ingredient.of(Items.LEATHER), 0.075F);
    public static final SwiftnessArmorMaterial ULTIMATE = new SwiftnessArmorMaterial(
            "vampirism:armor_of_swiftness_ultimate", TIER.ULTIMATE, 25, ArmorMaterial.createReduction(3, 8, 6, 3),
            12, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, () -> Ingredient.of(Items.LEATHER), 0.1F);

    private final @NotNull TIER tier;

    public ArmorOfSwiftnessItem(@NotNull ArmorItem.Type type, @NotNull SwiftnessArmorMaterial material) {
        super(material, type, new Item.Properties(), getModifiers(material));
        this.tier = material.getTier();
    }

    private static @NotNull Map<Attribute, Tuple<Double, AttributeModifier.Operation>> getModifiers(@NotNull SwiftnessArmorMaterial material) {
        HashMap<Attribute, Tuple<Double, AttributeModifier.Operation>> map = new HashMap<>();
        map.put(Attributes.MOVEMENT_SPEED, new Tuple<>(material.getSpeedReduction(), AttributeModifier.Operation.MULTIPLY_TOTAL));
        return map;
    }

    @Override
    public int getColor(ItemStack stack) {
        CompoundTag display = stack.getTagElement("display");
        return display != null && display.contains("color", 99) ? display.getInt("color") : -1;
    }

    @Environment(EnvType.CLIENT)
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip,
                                @NotNull TooltipFlag flag) {
        addTierInformation(tooltip);
        super.appendHoverText(stack, level, tooltip, flag);
    }

    @Override
    public TIER getVampirismTier() {
        return tier;
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull net.minecraft.world.entity.Entity entity,
                              int slotId, boolean selected) {
        super.inventoryTick(stack, level, entity, slotId, selected);
        if (entity instanceof Player player && !level.isClientSide && player.tickCount % 45 == 3 && this.getType() == Type.CHESTPLATE) {
            boolean fullSet = true;
            int boost = Integer.MAX_VALUE;
            for (ItemStack armorStack : player.getInventory().armor) {
                if (!armorStack.isEmpty() && armorStack.getItem() instanceof ArmorOfSwiftnessItem swiftness) {
                    boost = Math.min(boost, getJumpBoost(swiftness.getVampirismTier()));
                } else {
                    fullSet = false;
                    break;
                }
            }
            if (fullSet && boost > -1) {
                player.addEffect(new MobEffectInstance(MobEffects.JUMP, 50, boost, false, false));
            }
        }
    }

    private int getJumpBoost(@NotNull TIER tier) {
        return switch (tier) {
            case ULTIMATE -> 1;
            case ENHANCED -> 0;
            default -> -1;
        };
    }

    public static class SwiftnessArmorMaterial extends ArmorMaterial.Tiered {
        private final double speedReduction;

        public SwiftnessArmorMaterial(String name, @NotNull TIER tier, int maxDamageFactor,
                                      EnumMap<ArmorItem.Type, Integer> damageReduction, int enchantability,
                                      SoundEvent soundEvent, float toughness, float knockbackResistance,
                                      Supplier<Ingredient> repairMaterial, double speedReduction) {
            super(name, tier, maxDamageFactor, damageReduction, enchantability, soundEvent, toughness,
                    knockbackResistance, repairMaterial);
            this.speedReduction = speedReduction;
        }

        public double getSpeedReduction() {
            return speedReduction;
        }
    }
}
