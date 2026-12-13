package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskMasterSpawnPolicyTest {

    @Test
    void requiresACompleteEnabledOwnedVillageOutsideCapture() {
        assertTrue(TaskMasterSpawnPolicy.isEligibleVillage(true, true, false, false, true, false));
        assertFalse(TaskMasterSpawnPolicy.isEligibleVillage(false, true, false, false, true, false));
        assertFalse(TaskMasterSpawnPolicy.isEligibleVillage(true, false, false, false, true, false));
        assertFalse(TaskMasterSpawnPolicy.isEligibleVillage(true, true, true, false, true, false));
        assertFalse(TaskMasterSpawnPolicy.isEligibleVillage(true, true, false, true, true, false));
        assertFalse(TaskMasterSpawnPolicy.isEligibleVillage(true, true, false, false, false, false));
        assertFalse(TaskMasterSpawnPolicy.isEligibleVillage(true, true, false, false, true, true));
    }

    @Test
    void rollsOneInSixBelowTheVillagePopulationCap() {
        assertTrue(TaskMasterSpawnPolicy.shouldAttemptSpawn(4, 5, 0));
        for (int roll = 1; roll < 6; roll++) {
            assertFalse(TaskMasterSpawnPolicy.shouldAttemptSpawn(4, 5, roll));
        }
    }

    @Test
    void attemptsEveryCheckAtOrAboveThePopulationCap() {
        for (int roll = 0; roll < 6; roll++) {
            assertTrue(TaskMasterSpawnPolicy.shouldAttemptSpawn(5, 5, roll));
            assertTrue(TaskMasterSpawnPolicy.shouldAttemptSpawn(6, 5, roll));
            assertTrue(TaskMasterSpawnPolicy.shouldAttemptSpawn(0, 0, roll));
        }
    }

    @Test
    void rejectsAnInvalidRandomRoll() {
        assertThrows(IllegalArgumentException.class, () -> TaskMasterSpawnPolicy.shouldAttemptSpawn(0, 1, 6));
        assertThrows(IllegalArgumentException.class, () -> TaskMasterSpawnPolicy.shouldAttemptSpawn(0, 1, -1));
    }
}
