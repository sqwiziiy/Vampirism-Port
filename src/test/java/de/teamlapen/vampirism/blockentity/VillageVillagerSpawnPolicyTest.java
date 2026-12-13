package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillageVillagerSpawnPolicyTest {

    @Test
    void replenishesOnlyBelowTheConfiguredBedAndVillagerCap() {
        assertTrue(VillageVillagerSpawnPolicy.shouldReplenish(4, 5));
        assertFalse(VillageVillagerSpawnPolicy.shouldReplenish(5, 5));
        assertFalse(VillageVillagerSpawnPolicy.shouldReplenish(6, 5));
        assertFalse(VillageVillagerSpawnPolicy.shouldReplenish(0, 0));
    }

    @Test
    void onlyVampireOwnedVillagesCanRollAConvertedVillager() {
        assertTrue(VillageVillagerSpawnPolicy.shouldSpawnConvertedVillager(true, true));
        assertFalse(VillageVillagerSpawnPolicy.shouldSpawnConvertedVillager(true, false));
        assertFalse(VillageVillagerSpawnPolicy.shouldSpawnConvertedVillager(false, true));
    }

    @Test
    void onlyHunterOwnedVillagesMarkReplenishedVillagersPoisonous() {
        assertTrue(VillageVillagerSpawnPolicy.shouldHavePoisonousBlood(true));
        assertFalse(VillageVillagerSpawnPolicy.shouldHavePoisonousBlood(false));
    }
}
