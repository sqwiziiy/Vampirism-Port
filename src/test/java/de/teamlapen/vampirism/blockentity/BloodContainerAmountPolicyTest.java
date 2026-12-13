package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BloodContainerAmountPolicyTest {
    private static final int CAPACITY_MB = 12_600;

    @Test
    void preservesAmountsBetweenBloodUnitBoundaries() {
        for (int amount : new int[]{0, 1, 99, 150, CAPACITY_MB}) {
            assertEquals(amount, BloodContainerAmountPolicy.clampToCapacity(amount, CAPACITY_MB));
        }
    }

    @Test
    void clampsOnlyAtZeroAndTankCapacity() {
        assertEquals(0, BloodContainerAmountPolicy.clampToCapacity(-1, CAPACITY_MB));
        assertEquals(CAPACITY_MB, BloodContainerAmountPolicy.clampToCapacity(CAPACITY_MB + 1, CAPACITY_MB));
    }
}
