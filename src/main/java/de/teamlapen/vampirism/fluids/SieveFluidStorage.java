package de.teamlapen.vampirism.fluids;

import de.teamlapen.vampirism.api.general.BloodConversionRegistry;
import de.teamlapen.vampirism.core.ModFluids;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import org.jetbrains.annotations.NotNull;

/**
 * Blood Sieve tank.
 *
 * <p>The Forge sieve exposes a filtering tank: accepted input fluids are
 * converted to clean blood as they enter the tank, then the tank outputs blood.
 */
public class SieveFluidStorage extends VampirismFluidStorage {

    public SieveFluidStorage(long capacity, @NotNull Runnable onChanged) {
        super(capacity, onChanged, SieveFluidStorage::canConvertToBlood, ModFluids::isBlood);
    }

    @Override
    public long insert(@NotNull FluidVariant insertedVariant, long maxAmount, TransactionContext transaction) {
        if (maxAmount <= 0 || insertedVariant.isBlank() || !canConvertToBlood(insertedVariant)) {
            return 0;
        }

        FluidVariant blood = FluidVariant.of(ModFluids.BLOOD);
        if (!this.variant.isBlank() && !this.variant.equals(blood)) {
            return 0;
        }

        long freeSpace = Math.max(0, getCapacity() - this.amount);
        if (freeSpace <= 0) {
            return 0;
        }

        if (ModFluids.isBlood(insertedVariant)) {
            return super.insert(blood, maxAmount, transaction);
        }

        int requestedInputMb = VampirismFluidStorage.mbFromDroplets(maxAmount);
        if (requestedInputMb <= 0) {
            return 0;
        }

        float factor = BloodConversionRegistry.getBloodValue(insertedVariant.getFluid());
        if (factor <= 0) {
            return 0;
        }

        int maxBySpaceMb = (int) Math.floor(VampirismFluidStorage.mbFromDroplets(freeSpace) / factor);
        int inputMb = Math.min(requestedInputMb, maxBySpaceMb);
        int bloodMb = BloodConversionRegistry.getBloodFromFluid(insertedVariant.getFluid(), inputMb);
        if (inputMb <= 0 || bloodMb <= 0) {
            return 0;
        }

        long insertedBlood = super.insert(blood, VampirismFluidStorage.dropletsFromMb(bloodMb), transaction);
        return insertedBlood > 0 ? VampirismFluidStorage.dropletsFromMb(inputMb) : 0;
    }

    public static boolean canConvertToBlood(@NotNull FluidVariant variant) {
        return ModFluids.isBlood(variant) || (!variant.isBlank() && BloodConversionRegistry.existsBloodValue(variant.getFluid()));
    }
}
