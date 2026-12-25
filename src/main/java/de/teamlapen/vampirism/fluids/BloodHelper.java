package de.teamlapen.vampirism.fluids;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.BloodContainerBlock;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.items.BloodBottleItem;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * Provides several utility methods that are related to blood.
 * Fabric port of Forge's BloodHelper - adapted to use Fabric's item-based blood storage.
 */
public class BloodHelper {

    private static final Logger LOGGER = LogManager.getLogger(BloodHelper.class);

    /**
     * Checks if the given stack can store blood
     */
    public static boolean canStoreBlood(@NotNull ItemStack stack) {
        if (stack.getItem() instanceof BloodBottleItem) {
            return BloodBottleItem.getBlood(stack) < BloodBottleItem.CAPACITY;
        }
        if (stack.getItem() == ModBlocks.BLOOD_CONTAINER.asItem()) {
            int current = BloodContainerBlock.getBloodFromItemStack(stack);
            return current < de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity.CAPACITY;
        }
        return false;
    }

    private static boolean canStoreBloodInFirstPass(@NotNull ItemStack stack) {
        return stack.getItem() instanceof BloodBottleItem && canStoreBlood(stack);
    }

    /**
     * Returns the first glass bottle stack on the players hotbar
     */
    public static @NotNull ItemStack getGlassBottleInHotbar(@NotNull Inventory inventory) {
        return getGlassBottleInRange(inventory, Inventory.getSelectionSize());
    }

    /** Hotbar first, then the ordinary 27 backpack slots; no equipment/offhand slots. */
    private static @NotNull ItemStack getGlassBottleInInventory(@NotNull Inventory inventory) {
        return getGlassBottleInRange(inventory, Math.min(Inventory.getSelectionSize() * 4, inventory.getContainerSize()));
    }

    private static @NotNull ItemStack getGlassBottleInRange(@NotNull Inventory inventory, int endExclusive) {
        for (int i = 0; i < endExclusive; i++) {
            ItemStack itemStack = inventory.getItem(i);
            if (itemStack.is(Items.GLASS_BOTTLE)) {
                return itemStack;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Returns the amount of blood stored in the given stack (in mB)
     */
    public static int getBlood(@NotNull ItemStack stack) {
        if (stack.getItem() instanceof BloodBottleItem) {
            return BloodBottleItem.getBlood(stack);
        }
        if (stack.getItem() == ModBlocks.BLOOD_CONTAINER.asItem()) {
            return BloodContainerBlock.getBloodFromItemStack(stack);
        }
        return 0;
    }

    /**
     * Tries to fill blood into the given stack
     *
     * @param stack  The stack to fill
     * @param amount Amount in mB
     * @return Amount actually filled
     */
    public static int fill(@NotNull ItemStack stack, int amount) {
        if (stack.getItem() instanceof BloodBottleItem) {
            return BloodBottleItem.fill(stack, amount);
        }
        if (stack.getItem() == ModBlocks.BLOOD_CONTAINER.asItem()) {
            int current = BloodContainerBlock.getBloodFromItemStack(stack);
            int capacity = de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity.CAPACITY;
            int filled = Math.min(amount, capacity - current);
            if (filled > 0) {
                BloodContainerBlock.writeBloodToItemStack(stack, current + filled);
            }
            return filled;
        }
        return 0;
    }

    /**
     * Tries to drain blood from the given stack
     *
     * @param stack  The stack to drain
     * @param amount Amount in mB
     * @param exact  If only the exact amount should be drained or if less is ok too
     * @return Amount actually drained
     */
    public static int drain(@NotNull ItemStack stack, int amount, boolean exact) {
        if (stack.getItem() instanceof BloodBottleItem) {
            return BloodBottleItem.drain(stack, amount, exact);
        }
        if (stack.getItem() == ModBlocks.BLOOD_CONTAINER.asItem()) {
            int current = BloodContainerBlock.getBloodFromItemStack(stack);
            if (exact && current < amount) {
                return 0;
            }
            int drained = Math.min(current, amount);
            if (drained > 0) {
                BloodContainerBlock.writeBloodToItemStack(stack, current - drained);
            }
            return drained;
        }
        return 0;
    }

    /**
     * Fills the blood in container in the players inventory using multiple possible ways
     *
     * @param player Player whose inventory to fill
     * @param amt    Fluid amount in mB
     * @return Blood amount that could not be filled
     */
    public static int fillBloodIntoInventory(@NotNull Player player, int amt) {
        if (amt <= 0) return 0;

        // Phase 13A8: Check if main blood bar is full before filling bottles
        // This prevents overflow blood from being wasted
        boolean mainBarFull = VampirePlayer.getOpt(player)
                .map(vampire -> vampire.getBloodLevel() >= vampire.getBloodStats().getMaxBlood())
                .orElse(false);
        
        if (!mainBarFull) {
            // Main bar not full, don't fill bottles yet
            return amt;
        }

        // Step 1: Fill existing blood bottles, checking the hotbar before the main inventory.
        ItemStack stack = ItemStack.EMPTY;
        Inventory inventory = player.getInventory();
        int regularInventorySize = Math.min(Inventory.getSelectionSize() * 4, inventory.getContainerSize());
        for (int i = 0; i < regularInventorySize; i++) {
            ItemStack stack1 = inventory.getItem(i);
            if (!stack1.isEmpty() && canStoreBloodInFirstPass(stack1)) {
                stack = stack1;
                break;
            }
        }
        if (!stack.isEmpty()) {
            int filled = fill(stack, amt);
            if (filled > 0) {
                if (filled < amt) {
                    return fillBloodIntoInventory(player, amt - filled);
                } else {
                    return 0;
                }
            }
            LOGGER.warn("Could not execute bottle fill even though simulation was successful. Item: {} Amount: {}", stack, amt);
        }

        // Step 2: Convert glass bottles to blood bottles if config allows
        ItemStack glass = getGlassBottleInInventory(inventory);
        if (!glass.isEmpty() && VampirismConfig.COMMON.autoConvertGlassBottles.get()) {
            ItemStack bloodBottle = new ItemStack(ModItems.BLOOD_BOTTLE, 1);
            int filled = fill(bloodBottle, amt);
            if (filled > 0) {
                glass.shrink(1);
                if (glass.isEmpty()) {
                    inventory.removeItem(glass);
                }
                if (!inventory.add(bloodBottle)) {
                    player.drop(bloodBottle, false);
                }
                return fillBloodIntoInventory(player, amt - filled);
            }
        }

        // Step 3: If feeding adapter present, fill blood containers in inventory
        if (hasFeedingAdapterInHotbar(player.getInventory())) {
            ItemStack container = getBloodContainerInInventory(player.getInventory(), false, true);
            if (!container.isEmpty()) {
                int current = BloodContainerBlock.getBloodFromItemStack(container);
                int capacity = de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity.CAPACITY;
                int filled = Math.min(amt, capacity - current);
                BloodContainerBlock.writeBloodToItemStack(container, current + filled);
                return fillBloodIntoInventory(player, amt - filled);
            }
        }

        return amt;
    }

    /**
     * Checks if the player has a feeding adapter in their hotbar
     */
    public static boolean hasFeedingAdapterInHotbar(@NotNull Inventory inventory) {
        int hotbarSize = Inventory.getSelectionSize();
        for (int i = 0; i < hotbarSize; i++) {
            ItemStack itemStack = inventory.getItem(i);
            if (!itemStack.isEmpty() && itemStack.getItem().equals(ModItems.FEEDING_ADAPTER)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the first blood container in the inventory that matches the criteria
     *
     * @param inventory  The inventory to search
     * @param allowFull  Whether to include full containers
     * @param allowEmpty Whether to include empty containers
     * @return The first matching container, or EMPTY if none found
     */
    public static @NotNull ItemStack getBloodContainerInInventory(@NotNull Inventory inventory, boolean allowFull, boolean allowEmpty) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() == ModBlocks.BLOOD_CONTAINER.asItem()) {
                int amount = BloodContainerBlock.getBloodFromItemStack(stack);
                int capacity = de.teamlapen.vampirism.blockentity.BloodContainerBlockEntity.CAPACITY;
                FluidVariant variant = BloodContainerBlock.getFluidVariantFromItemStack(stack);
                boolean pureOrEmpty = amount == 0 || variant.equals(FluidVariant.of(ModFluids.BLOOD));
                if (pureOrEmpty && (allowFull || amount < capacity) && (allowEmpty || amount > 0)) {
                    return stack;
                }
            }
        }
        return ItemStack.EMPTY;
    }
}
