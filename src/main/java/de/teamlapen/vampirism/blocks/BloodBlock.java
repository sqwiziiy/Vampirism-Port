package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.core.ModFluids;

/**
 * Compatibility wrapper for older local references. Phase 17C registers
 * blood fluids through {@link VampirismLiquidBlock}.
 */
@Deprecated(forRemoval = false)
public class BloodBlock extends VampirismLiquidBlock {
    
    public BloodBlock() {
        super(ModFluids.BLOOD);
    }
}
