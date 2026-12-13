package de.teamlapen.vampirism.entity.player.tasks.req;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.api.entity.player.task.TaskRequirement;
import de.teamlapen.vampirism.core.ModTasks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public record ItemRequirement(@NotNull ResourceLocation id, @NotNull ItemStack stack,
                              @NotNull Component description) implements TaskRequirement.Requirement<Item> {

    public static final Codec<ItemRequirement> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            ResourceLocation.CODEC.optionalFieldOf("id").forGetter(i -> Optional.of(i.id)),
            ItemStack.CODEC.fieldOf("item").forGetter(i -> i.stack),
            ExtraCodecs.COMPONENT.fieldOf("description").forGetter(i -> i.description)
    ).apply(inst, (id, item, desc) -> new ItemRequirement(id.orElseGet(() -> BuiltInRegistries.ITEM.getKey(item.getItem())), item, desc)));

    public ItemRequirement(ItemStack itemRequirement, Component description) {
        this(BuiltInRegistries.ITEM.getKey(itemRequirement.getItem()), itemRequirement, description);
    }

    @Override
    public int getAmount(IFactionPlayer<?> player) {
        return this.stack.getCount();
    }

    public @NotNull ItemStack getItemStack() {
        return this.stack;
    }

    @Override
    public @NotNull Item getStat(IFactionPlayer<?> player) {
        return this.stack.getItem();
    }

    @Override
    public @NotNull TaskRequirement.Type getType() {
        return TaskRequirement.Type.ITEMS;
    }

    @Override
    public void removeRequirement(@NotNull IFactionPlayer<?> player) {
        var representingPlayer = player.getRepresentingPlayer();
        Inventory inventory = representingPlayer.getInventory();
        ItemStack required = this.stack;
        inventory.clearOrCountMatchingItems(candidate -> ItemStack.isSameItem(candidate, required)
                        && candidate.getDamageValue() == required.getDamageValue()
                        && ItemStack.isSameItemSameTags(candidate, required),
                getAmount(player), representingPlayer.inventoryMenu.getCraftSlots());
    }

    @Override
    public Codec<? extends TaskRequirement.Requirement<?>> codec() {
        return ModTasks.ITEM_REQUIREMENT;
    }
}
