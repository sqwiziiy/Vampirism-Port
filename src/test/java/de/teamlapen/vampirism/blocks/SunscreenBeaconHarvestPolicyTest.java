package de.teamlapen.vampirism.blocks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SunscreenBeaconHarvestPolicyTest {
    @Test
    void disabledSettingMatchesForgeUnmineableState() {
        assertEquals(-1.0F, SunscreenBeaconHarvestPolicy.destroyProgress(false));
        assertEquals(3600000.0F, SunscreenBeaconHarvestPolicy.explosionResistance(false));
    }

    @Test
    void enabledSettingMatchesForgeMineableState() {
        assertEquals(50.0F, SunscreenBeaconHarvestPolicy.destroyProgress(true));
        assertEquals(50.0F, SunscreenBeaconHarvestPolicy.explosionResistance(true));
    }
}
