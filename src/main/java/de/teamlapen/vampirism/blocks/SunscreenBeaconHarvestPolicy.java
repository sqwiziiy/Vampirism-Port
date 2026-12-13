package de.teamlapen.vampirism.blocks;

/** Pure Forge-parity values for the configurable sunscreen beacon harvest rule. */
public final class SunscreenBeaconHarvestPolicy {
    private SunscreenBeaconHarvestPolicy() {
    }

    public static float destroyProgress(boolean mineable) {
        return mineable ? 50.0F : -1.0F;
    }

    public static float explosionResistance(boolean mineable) {
        return mineable ? 50.0F : 3600000.0F;
    }
}
