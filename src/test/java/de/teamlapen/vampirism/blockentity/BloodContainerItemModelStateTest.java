package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BloodContainerItemModelStateTest {
    private static final int LEVEL_AMOUNT_MB = 900;

    @Test
    void mapsEveryForgeLevelBoundaryForBothFluids() {
        assertEquals(0, BloodContainerItemModelState.modelState(0, true, false));
        for (int level = 1; level <= BloodContainerItemModelState.FLUID_LEVELS; level++) {
            int amountAtBoundary = level * LEVEL_AMOUNT_MB;
            int amountBeforeNext = amountAtBoundary + LEVEL_AMOUNT_MB - 1;
            assertEquals(level, BloodContainerItemModelState.modelState(amountAtBoundary, true, false));
            assertEquals(level, BloodContainerItemModelState.modelState(amountBeforeNext, true, false));
            assertEquals(14 + level, BloodContainerItemModelState.modelState(amountAtBoundary, false, true));
            assertEquals(14 + level, BloodContainerItemModelState.modelState(amountBeforeNext, false, true));
        }
    }

    @Test
    void preservesForgeMinimumLevelFloorSaturationAndSafeFallbacks() {
        assertEquals(1, BloodContainerItemModelState.modelState(1, true, false));
        assertEquals(1, BloodContainerItemModelState.modelState(899, true, false));
        assertEquals(1, BloodContainerItemModelState.modelState(900, true, false));
        assertEquals(2, BloodContainerItemModelState.modelState(1800, true, false));
        assertEquals(14, BloodContainerItemModelState.modelState(12_600, true, false));
        assertEquals(14, BloodContainerItemModelState.modelState(Integer.MAX_VALUE, true, false));
        assertEquals(28, BloodContainerItemModelState.modelState(Integer.MAX_VALUE, false, true));
        assertEquals(0, BloodContainerItemModelState.modelState(-1, true, false));
        assertEquals(0, BloodContainerItemModelState.modelState(1000, false, false));
        assertEquals(0, BloodContainerItemModelState.modelState(1000, true, true));
    }
}
