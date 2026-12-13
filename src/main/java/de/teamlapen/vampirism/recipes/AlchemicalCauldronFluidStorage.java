package de.teamlapen.vampirism.recipes;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Read-only simulation of a safe Forge-compatible fluid-container drain. */
public final class AlchemicalCauldronFluidStorage {
    private AlchemicalCauldronFluidStorage() {
    }

    public static boolean canConsume(@NotNull ItemStack stack, @NotNull FluidVariant fluid,
                                     long requiredDroplets) {
        if (stack.isEmpty() || stack.getCount() != 1 || fluid.isBlank() || requiredDroplets <= 0) {
            return false;
        }
        Storage<FluidVariant> storage = findStorage(stack);
        if (storage == null) {
            return false;
        }
        try (Transaction outer = Transaction.openOuter()) {
            if (!hasEnough(storage, fluid, requiredDroplets)) {
                return false;
            }
            return acceptedDrain(storage, fluid, requiredDroplets, outer) > 0;
        }
    }

    /** Mirrors Forge recipe matching: identity and full required amount are checked before draining. */
    public static boolean hasEnough(@NotNull Storage<FluidVariant> storage, @NotNull FluidVariant fluid,
                                    long requiredDroplets) {
        if (requiredDroplets <= 0 || fluid.isBlank()) {
            return false;
        }
        long available = 0;
        for (StorageView<FluidVariant> view : storage) {
            if (view.isResourceBlank() || !fluid.equals(view.getResource()) || view.getAmount() <= 0) {
                continue;
            }
            long remaining = requiredDroplets - available;
            if (view.getAmount() >= remaining) {
                return true;
            }
            available += view.getAmount();
        }
        return false;
    }

    /** Applies the accepted extraction policy under the caller's transaction. */
    public static long acceptedDrain(@NotNull Storage<FluidVariant> storage, @NotNull FluidVariant fluid,
                                     long requiredDroplets, @NotNull TransactionContext transaction) {
        if (requiredDroplets <= 0 || fluid.isBlank() || !hasEnough(storage, fluid, requiredDroplets)) {
            return 0;
        }
        long exactDrain;
        try (Transaction exact = transaction.openNested()) {
            exactDrain = storage.extract(fluid, requiredDroplets, exact);
            if (exactDrain == requiredDroplets) {
                exact.commit();
                return exactDrain;
            }
        }

        try (Transaction bucketFallback = transaction.openNested()) {
            long fallbackDrain = storage.extract(fluid, FluidConstants.BUCKET, bucketFallback);
            long accepted = AlchemicalCauldronFluidAmountPolicy.acceptedDrain(
                    requiredDroplets, exactDrain, fallbackDrain);
            if (accepted > 0) {
                bucketFallback.commit();
            }
            return accepted;
        }
    }

    @Nullable
    private static Storage<FluidVariant> findStorage(ItemStack stack) {
        return ContainerItemContext.withConstant(stack).find(FluidStorage.ITEM);
    }
}
