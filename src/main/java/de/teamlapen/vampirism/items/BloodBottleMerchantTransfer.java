package de.teamlapen.vampirism.items;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Server-safe handling for legacy Forge trades whose Blood Bottle result count exceeds one. */
public final class BloodBottleMerchantTransfer {
    private static final int MERCHANT_RESULT_SLOT = 2;
    private static final int PLAYER_SLOTS_START = 3;
    private static final int PLAYER_SLOTS_END = 39;

    private BloodBottleMerchantTransfer() {
    }

    public static boolean allowClick(AbstractContainerMenu menu, int slotIndex, ClickType clickType, Player player) {
        if (!(menu instanceof MerchantMenu) || slotIndex != MERCHANT_RESULT_SLOT) {
            return true;
        }
        ItemStack result = menu.getSlot(MERCHANT_RESULT_SLOT).getItem();
        if (!isIllegalBottleStack(result)) {
            return true;
        }

        if (clickType == ClickType.QUICK_MOVE) {
            return availablePlayerSlots(menu, result) >= result.getCount();
        }
        if (clickType == ClickType.PICKUP && menu.getCarried().isEmpty()) {
            // The cursor holds one bottle; every remaining bottle needs its own slot.
            return availablePlayerSlots(menu, result) >= result.getCount() - 1;
        }
        // Swaps, throws, clone and drag paths cannot safely represent this multi-result.
        return false;
    }

    public static boolean allowQuickMove(MerchantMenu menu, int slotIndex) {
        if (slotIndex != MERCHANT_RESULT_SLOT) {
            return true;
        }
        ItemStack result = menu.getSlot(MERCHANT_RESULT_SLOT).getItem();
        return !isIllegalBottleStack(result) || availablePlayerSlots(menu, result) >= result.getCount();
    }

    /**
     * Handles the one legacy trade whose advertised output exceeds the Blood Bottle stack limit.
     * Returns {@code null} for all other clicks so vanilla keeps its normal transfer path.
     */
    public static @Nullable ItemStack quickMove(MerchantMenu menu, Player player, int slotIndex,
                                                Runnable playTradeSound) {
        if (slotIndex != MERCHANT_RESULT_SLOT) {
            return null;
        }
        Slot resultSlot = menu.getSlot(MERCHANT_RESULT_SLOT);
        ItemStack result = resultSlot.getItem();
        if (!isIllegalBottleStack(result)) {
            return null;
        }

        int count = result.getCount();
        List<Slot> destinations = new ArrayList<>(count);
        ItemStack singleBottle = result.copy();
        singleBottle.setCount(1);
        int end = Math.min(PLAYER_SLOTS_END, menu.slots.size());
        for (int index = PLAYER_SLOTS_START; index < end && destinations.size() < count; index++) {
            Slot candidate = menu.getSlot(index);
            if (candidate.getItem().isEmpty() && candidate.mayPlace(singleBottle)) {
                destinations.add(candidate);
            }
        }
        if (destinations.size() != count) {
            return ItemStack.EMPTY;
        }

        ItemStack original = result.copy();
        for (Slot destination : destinations) {
            destination.setByPlayer(singleBottle.copy());
        }

        // Match MerchantMenu.quickMoveStack's one-trade callback ordering and return contract.
        resultSlot.onQuickCraft(ItemStack.EMPTY, original);
        playTradeSound.run();
        resultSlot.setByPlayer(ItemStack.EMPTY);
        resultSlot.onTake(player, ItemStack.EMPTY);
        return original;
    }

    public static void splitPickedUpResult(AbstractContainerMenu menu, int slotIndex, ClickType clickType, Player player) {
        if (player.level().isClientSide || !(menu instanceof MerchantMenu)
                || slotIndex != MERCHANT_RESULT_SLOT || clickType != ClickType.PICKUP) {
            return;
        }
        ItemStack carried = menu.getCarried();
        if (!isIllegalBottleStack(carried)) {
            return;
        }

        int extraCount = carried.getCount() - 1;
        ItemStack singleBottle = carried.copy();
        singleBottle.setCount(1);
        carried.setCount(1);
        for (int i = 0; i < extraCount; i++) {
            ItemStack extra = singleBottle.copy();
            if (!player.getInventory().add(extra)) {
                player.drop(extra, false);
            }
        }
        menu.broadcastChanges();
    }

    private static int availablePlayerSlots(AbstractContainerMenu menu, ItemStack result) {
        ItemStack singleBottle = result.copy();
        singleBottle.setCount(1);
        int available = 0;
        int end = Math.min(PLAYER_SLOTS_END, menu.slots.size());
        for (int index = PLAYER_SLOTS_START; index < end; index++) {
            Slot slot = menu.getSlot(index);
            if (slot.getItem().isEmpty() && slot.mayPlace(singleBottle)) {
                available++;
            }
        }
        return available;
    }

    private static boolean isIllegalBottleStack(ItemStack stack) {
        return stack.getItem() instanceof BloodBottleItem && stack.getCount() > 1;
    }
}
