package de.teamlapen.vampirism.items;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.items.IFactionExclusiveItem;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.util.ArmorMaterial;
import de.teamlapen.vampirism.util.ClientPlayerProvider;
import de.teamlapen.vampirism.util.Helper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class VampireClothingItem extends ArmorItem implements IFactionExclusiveItem {
    public static final ArmorMaterial VAMPIRE_CLOTH = new ArmorMaterial(
            "vampire_cloth", 15, ArmorMaterial.createReduction(1, 3, 2, 1),
            15, SoundEvents.ARMOR_EQUIP_LEATHER, 0, 0, () -> Ingredient.of(ModItems.HUMAN_HEART));

    public VampireClothingItem(@NotNull ArmorItem.Type type) {
        super(VAMPIRE_CLOTH, type, new Item.Properties().defaultDurability(ArmorMaterials.IRON.getDurabilityForType(type)));
    }

    @Environment(EnvType.CLIENT)
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip,
                                @NotNull TooltipFlag flag) {
        this.addFactionToolTips(stack, level, tooltip, flag, ClientPlayerProvider.getClientPlayer());
    }

    public boolean canEquip(ItemStack stack, net.minecraft.world.entity.EquipmentSlot armorType, Entity entity) {
        return Helper.isVampire(entity);
    }

    @Nullable
    @Override
    public IFaction<?> getExclusiveFaction(@NotNull ItemStack stack) {
        return VReference.VAMPIRE_FACTION;
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity entity, int slotId, boolean selected) {
        super.inventoryTick(stack, level, entity, slotId, selected);
        if (entity instanceof Player player && !level.isClientSide && player.tickCount % 16 == 8) {
            ItemStack equippedStack = player.getItemBySlot(this.type.getSlot());
            if (equippedStack == stack && !Helper.isVampire(player)) {
                player.addEffect(new MobEffectInstance(ModEffects.POISON.get(), 20, 1));
            }
        }
    }
}
