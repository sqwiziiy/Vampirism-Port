package de.teamlapen.vampirism.fluids;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModFluids;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.items.BloodBottleItem;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantItemStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

/** Fabric Transfer API view of the Forge blood-bottle fluid handler. */
public final class BloodBottleFluidStorage extends SingleVariantItemStorage<FluidVariant> {

    private static final long TRANSFER_QUANTUM = VampirismFluidStorage.dropletsFromMb(VReference.FOOD_TO_FLUID_BLOOD);
    private static final long CAPACITY = VampirismFluidStorage.dropletsFromMb(BloodBottleItem.CAPACITY);

    public BloodBottleFluidStorage(@NotNull ContainerItemContext context) {
        super(context);
    }

    @Override
    protected @NotNull FluidVariant getBlankResource() {
        return FluidVariant.blank();
    }

    @Override
    protected @NotNull FluidVariant getResource(@NotNull ItemVariant currentVariant) {
        return storedAmountMb(currentVariant) > 0 ? FluidVariant.of(ModFluids.BLOOD) : FluidVariant.blank();
    }

    @Override
    protected long getAmount(@NotNull ItemVariant currentVariant) {
        return VampirismFluidStorage.dropletsFromMb(storedAmountMb(currentVariant));
    }

    @Override
    protected long getCapacity(@NotNull FluidVariant variant) {
        return ModFluids.isBlood(variant) ? CAPACITY : 0;
    }

    @Override
    protected @NotNull ItemVariant getUpdatedVariant(@NotNull ItemVariant currentVariant,
                                                      @NotNull FluidVariant newResource, long newAmount) {
        if (newAmount <= 0 && VampirismConfig.COMMON.autoConvertGlassBottles.get()) {
            return ItemVariant.of(Items.GLASS_BOTTLE);
        }
        ItemStack updated = currentVariant.toStack();
        BloodBottleItem.setBlood(updated, VampirismFluidStorage.mbFromDroplets(newAmount));
        return ItemVariant.of(updated);
    }

    @Override
    protected boolean canInsert(@NotNull FluidVariant resource) {
        return ModFluids.isBlood(resource);
    }

    @Override
    protected boolean canExtract(@NotNull FluidVariant resource) {
        return ModFluids.isBlood(resource);
    }

    @Override
    public long insert(@NotNull FluidVariant resource, long maxAmount, @NotNull TransactionContext transaction) {
        StoragePreconditions.notBlankNotNegative(resource, maxAmount);
        return super.insert(resource, roundToBottleUnits(maxAmount), transaction);
    }

    @Override
    public long extract(@NotNull FluidVariant resource, long maxAmount, @NotNull TransactionContext transaction) {
        StoragePreconditions.notBlankNotNegative(resource, maxAmount);
        return super.extract(resource, roundToBottleUnits(maxAmount), transaction);
    }

    private static int storedAmountMb(ItemVariant currentVariant) {
        if (!currentVariant.isOf(ModItems.BLOOD_BOTTLE)) {
            return 0;
        }
        return Math.max(0, Math.min(BloodBottleItem.CAPACITY, BloodBottleItem.getBlood(currentVariant.toStack())));
    }

    private static long roundToBottleUnits(long amount) {
        return amount - amount % TRANSFER_QUANTUM;
    }
}
