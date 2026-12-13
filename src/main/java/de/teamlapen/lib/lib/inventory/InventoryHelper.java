package de.teamlapen.lib.lib.inventory;

import de.teamlapen.lib.lib.util.ItemStackUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.BiPredicate;

public class InventoryHelper {

    public static @NotNull ItemStack checkItems(@NotNull Container inventory, Item @NotNull [] items, int @NotNull [] amounts, @NotNull BiPredicate<Item, Item> compareFunction) {
        if (inventory.getContainerSize() < amounts.length || items.length != amounts.length) {
            throw new IllegalArgumentException("There has to be one itemstack and amount value for each item");
        }
        for (int i = 0; i < items.length; i++) {
            ItemStack stack = inventory.getItem(i);
            int actual = (!stack.isEmpty() && compareFunction.test(stack.getItem(), items[i])) ? stack.getCount() : 0;
            if (actual < amounts[i]) {
                return new ItemStack(items[i], amounts[i] - actual);
            }
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack checkItems(@NotNull Container inventory, Item @NotNull [] items, int @NotNull [] amounts) {
        return checkItems(inventory, items, amounts, Object::equals);
    }

    public static void removeItems(@NotNull Container inventory, int... amounts) {
        if (inventory.getContainerSize() < amounts.length) {
            throw new IllegalArgumentException("There has to be one itemstack value for each amount");
        }
        for (int i = 0; i < amounts.length; i++) {
            inventory.removeItem(i, amounts[i]);
        }
    }

    /**
     * NOTE: Forge's IItemHandler capability is not available in Fabric.
     * This always returns empty. Phase 9 (Transfer API) will provide a proper implementation.
     */
    @NotNull
    public static Optional<BlockEntity> tryGetItemHandler(@NotNull BlockGetter world, @NotNull BlockPos pos, @Nullable Direction side) {
        BlockState state = world.getBlockState(pos);
        if (state.hasBlockEntity()) {
            return Optional.ofNullable(world.getBlockEntity(pos));
        }
        return Optional.empty();
    }

    public static void writeInventoryToTag(@NotNull CompoundTag tag, @NotNull SimpleContainer inventory) {
        ListTag listTag = new ListTag();
        for (int i = 0; i < inventory.getContainerSize(); ++i) {
            ItemStack itemstack = inventory.getItem(i);
            if (!itemstack.isEmpty()) {
                listTag.add(itemstack.save(new CompoundTag()));
            }
        }
        tag.put("inventory", listTag);
    }

    public static void readInventoryFromTag(@NotNull CompoundTag tag, @NotNull SimpleContainer inventory) {
        ListTag list = tag.getList("inventory", 10);
        for (int i = 0; i < list.size(); ++i) {
            ItemStack itemstack = ItemStack.of(list.getCompound(i));
            if (!itemstack.isEmpty()) {
                inventory.addItem(itemstack);
            }
        }
    }

    public static boolean canMergeStacks(@NotNull ItemStack stack1, @NotNull ItemStack stack2, int invLimit) {
        return !stack1.isEmpty() && ItemStack.isSameItemSameTags(stack1, stack2) && stack1.isStackable() && stack1.getCount() < stack1.getMaxStackSize() && stack1.getCount() < Math.min(invLimit, stack1.getMaxStackSize());
    }

    public static void addStackToSlotWithoutCheck(@NotNull Container inv, int slot, @NotNull ItemStack addStack) {
        int newCount = addStack.getCount();
        ItemStack existingStack = inv.getItem(slot);
        int oldCount = existingStack.getCount();
        int addAmount = Math.min(newCount, Math.min(inv.getMaxStackSize() - oldCount, addStack.getMaxStackSize() - oldCount));
        if (addAmount == 0) {
            return;
        }
        if (existingStack.isEmpty()) {
            inv.setItem(slot, addStack.split(addAmount));
        } else {
            existingStack.setCount(oldCount + addAmount);
            addStack.shrink(addAmount);
        }
    }

    @Nullable
    public static ItemStack getFirst(@NotNull Container inventory, Item set) {
        for (int i = 0; i < inventory.getContainerSize(); ++i) {
            ItemStack itemstack = inventory.getItem(i);
            if (set == itemstack.getItem() && itemstack.getCount() > 0) {
                return itemstack;
            }
        }
        return null;
    }
}
