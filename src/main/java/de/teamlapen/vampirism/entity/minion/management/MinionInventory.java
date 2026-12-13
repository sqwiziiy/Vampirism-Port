package de.teamlapen.vampirism.entity.minion.management;

import com.google.common.collect.ImmutableList;
import de.teamlapen.vampirism.api.entity.minion.IMinionInventory;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class MinionInventory implements IMinionInventory {

    private final NonNullList<ItemStack> inventory = NonNullList.withSize(25, ItemStack.EMPTY);
    private final NonNullList<ItemStack> inventoryHands = NonNullList.withSize(2, ItemStack.EMPTY);
    private final NonNullList<ItemStack> inventoryArmor = NonNullList.withSize(4, ItemStack.EMPTY);
    private final List<NonNullList<ItemStack>> allInventories = ImmutableList.of(this.inventoryHands, this.inventoryArmor, this.inventory);
    private int availableSize = 9;

    public int getAvailableSize() {
        return availableSize;
    }

    public void setAvailableSize(int availableSize) {
        if (availableSize != 9 && availableSize != 12 && availableSize != 15) {
            availableSize = 9;
        }
        this.availableSize = availableSize;
    }

    public @NotNull NonNullList<ItemStack> getInventoryHands() {
        return inventoryHands;
    }

    public @NotNull NonNullList<ItemStack> getInventoryArmor() {
        return inventoryArmor;
    }

    @Override
    public @NotNull List<NonNullList<ItemStack>> getAllInventorys() {
        return allInventories;
    }

    @Override
    public void addItemStack(@NotNull ItemStack stack) {
        ItemStack remainder = insertItemStack(stack);
        stack.setCount(remainder.getCount());
    }

    public @NotNull ItemStack insertItemStack(@NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack working = stack.copy();
        int maxMainSlot = 6 + this.availableSize;
        for (int slot = 6; slot < maxMainSlot && !working.isEmpty(); slot++) {
            ItemStack existing = this.getItem(slot);
            if (existing.isEmpty() || !ItemStack.isSameItemSameTags(existing, working)) {
                continue;
            }
            int maxStack = Math.min(this.getMaxStackSize(), existing.getMaxStackSize());
            int free = maxStack - existing.getCount();
            if (free <= 0) {
                continue;
            }
            int move = Math.min(free, working.getCount());
            existing.grow(move);
            working.shrink(move);
            this.setItem(slot, existing);
        }
        for (int slot = 6; slot < maxMainSlot && !working.isEmpty(); slot++) {
            ItemStack existing = this.getItem(slot);
            if (!existing.isEmpty()) {
                continue;
            }
            int maxStack = Math.min(this.getMaxStackSize(), working.getMaxStackSize());
            int move = Math.min(maxStack, working.getCount());
            ItemStack placed = working.copy();
            placed.setCount(move);
            this.setItem(slot, placed);
            working.shrink(move);
        }
        if (working.getCount() != stack.getCount()) {
            this.setChanged();
        }
        return working;
    }

    @Override
    public int getContainerSize() {
        return 6 + availableSize;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : inventoryHands) {
            if (!stack.isEmpty()) return false;
        }
        for (ItemStack stack : inventoryArmor) {
            if (!stack.isEmpty()) return false;
        }
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public @NotNull ItemStack getItem(int slot) {
        if (slot < 0) return ItemStack.EMPTY;
        if (slot < 2) return inventoryHands.get(slot);
        if (slot < 6) return inventoryArmor.get(slot - 2);
        if (slot < 6 + availableSize) return inventory.get(slot - 6);
        return ItemStack.EMPTY;
    }

    @Override
    public @NotNull ItemStack removeItem(int slot, int amount) {
        ItemStack stack = getItem(slot);
        return !stack.isEmpty() && amount > 0 ? stack.split(amount) : ItemStack.EMPTY;
    }

    @Override
    public @NotNull ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = getItem(slot);
        if (!stack.isEmpty()) {
            setItem(slot, ItemStack.EMPTY);
        }
        return stack;
    }

    @Override
    public void setItem(int slot, @NotNull ItemStack stack) {
        if (slot < 0) return;
        if (slot < 2) {
            inventoryHands.set(slot, stack);
        } else if (slot < 6) {
            inventoryArmor.set(slot - 2, stack);
        } else if (slot < 6 + availableSize) {
            inventory.set(slot - 6, stack);
        }
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        inventoryHands.clear();
        inventoryArmor.clear();
        inventory.clear();
    }

    public void read(@NotNull ListTag list) {
        clearContent();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            int slot = tag.getByte("Slot") & 255;
            ItemStack stack = ItemStack.of(tag);
            if (!stack.isEmpty()) {
                if (slot < inventoryHands.size()) {
                    inventoryHands.set(slot, stack);
                } else if (slot >= 10 && slot < inventoryArmor.size() + 10) {
                    inventoryArmor.set(slot - 10, stack);
                } else if (slot >= 20 && slot < inventory.size() + 20) {
                    inventory.set(slot - 20, stack);
                }
            }
        }
    }

    public @NotNull ListTag write(@NotNull ListTag list) {
        for (int i = 0; i < inventoryHands.size(); i++) {
            writeSlot(list, i, inventoryHands.get(i));
        }
        for (int i = 0; i < inventoryArmor.size(); i++) {
            writeSlot(list, i + 10, inventoryArmor.get(i));
        }
        for (int i = 0; i < inventory.size(); i++) {
            writeSlot(list, i + 20, inventory.get(i));
        }
        return list;
    }

    private static void writeSlot(@NotNull ListTag list, int slot, @NotNull ItemStack stack) {
        if (!stack.isEmpty()) {
            CompoundTag tag = new CompoundTag();
            tag.putByte("Slot", (byte) slot);
            stack.save(tag);
            list.add(tag);
        }
    }
}
