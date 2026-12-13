package de.teamlapen.vampirism.fluids;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.function.Predicate;

/**
 * Shared single-tank storage for Vampirism machine fluids.
 *
 * <p>Fabric Transfer API amounts are droplets. Vampirism's gameplay logic and
 * old Forge data use mB-like integer amounts, so helper methods convert at
 * 1 bucket = 1000 mB = 81000 droplets.
 */
public class VampirismFluidStorage extends SingleVariantStorage<FluidVariant> {

    public static final long DROPLETS_PER_MB = FluidConstants.BUCKET / 1000L;

    private final long capacity;
    private final @NotNull Runnable onChanged;
    private final @NotNull Predicate<FluidVariant> insertPredicate;
    private final @NotNull Predicate<FluidVariant> extractPredicate;

    public VampirismFluidStorage(long capacity, @NotNull Runnable onChanged,
                                 @NotNull Predicate<FluidVariant> insertPredicate,
                                 @NotNull Predicate<FluidVariant> extractPredicate) {
        this.capacity = capacity;
        this.onChanged = onChanged;
        this.insertPredicate = insertPredicate;
        this.extractPredicate = extractPredicate;
    }

    public static long dropletsFromMb(int amountMb) {
        return Math.max(0, amountMb) * DROPLETS_PER_MB;
    }

    public static int mbFromDroplets(long droplets) {
        return (int) Math.max(0, droplets / DROPLETS_PER_MB);
    }

    @Override
    protected @NotNull FluidVariant getBlankVariant() {
        return FluidVariant.blank();
    }

    @Override
    protected long getCapacity(@NotNull FluidVariant variant) {
        return capacity;
    }

    @Override
    protected boolean canInsert(@NotNull FluidVariant variant) {
        return insertPredicate.test(variant);
    }

    @Override
    protected boolean canExtract(@NotNull FluidVariant variant) {
        return extractPredicate.test(variant);
    }

    @Override
    protected void onFinalCommit() {
        onChanged.run();
    }

    public int getAmountMb() {
        return mbFromDroplets(amount);
    }

    public int getCapacityMb() {
        return mbFromDroplets(capacity);
    }

    public int getFluidTypeCode() {
        if (variant.isBlank()) {
            return 0;
        }
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(variant.getFluid());
        if (id == null) {
            return 0;
        }
        if ("vampirism".equals(id.getNamespace()) && "blood".equals(id.getPath())) {
            return 1;
        }
        if ("vampirism".equals(id.getNamespace()) && "impure_blood".equals(id.getPath())) {
            return 2;
        }
        return 3;
    }

    public void readNbt(@NotNull CompoundTag tag) {
        if (tag.contains("variant", Tag.TAG_COMPOUND)) {
            this.variant = FluidVariant.fromNbt(tag.getCompound("variant"));
        } else {
            this.variant = FluidVariant.blank();
        }
        if (this.variant.isBlank()) {
            this.amount = 0;
        } else {
            this.amount = Math.max(0, Math.min(tag.getLong("amount"), getCapacity(this.variant)));
        }
        if (this.amount == 0) {
            this.variant = FluidVariant.blank();
        }
    }

    public void writeNbt(@NotNull CompoundTag tag) {
        if (!variant.isBlank() && amount > 0) {
            tag.put("variant", variant.toNbt());
            tag.putLong("amount", amount);
        }
    }
}
