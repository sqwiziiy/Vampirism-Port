package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.core.ModFluids;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** Read-only selector for the Blood Container's inventory item model. */
public final class BloodContainerItemModelState {
    public static final int EMPTY = 0;
    public static final int FLUID_LEVELS = 14;
    public static final int MODEL_STATES = FLUID_LEVELS * 2 + 1;

    private BloodContainerItemModelState() {
    }

    /**
     * Returns 0 for an empty/unsupported stack, 1..14 for clean blood, and 15..28 for impure blood.
     * Reads the canonical item tag without creating or changing it.
     */
    public static int fromStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return EMPTY;
        }

        CompoundTag tag = stack.getTag();
        int amount = BloodContainerBlockEntity.readBloodAmountFromStackTag(tag);
        FluidVariant fluid = BloodContainerBlockEntity.readFluidVariantFromStackTag(tag);
        return modelState(amount, ModFluids.isBlood(fluid), ModFluids.isImpureBlood(fluid));
    }

    /** Pure Forge-compatible amount-to-model mapping. Fluid flags must identify exactly one supported variant. */
    public static int modelState(int amountMb, boolean cleanBlood, boolean impureBlood) {
        if (amountMb <= 0 || cleanBlood == impureBlood) {
            return EMPTY;
        }
        int level = Math.max(1, Math.min(FLUID_LEVELS,
                amountMb / BloodContainerBlockEntity.LEVEL_AMOUNT));
        return impureBlood ? FLUID_LEVELS + level : level;
    }
}
