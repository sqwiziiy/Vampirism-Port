package de.teamlapen.vampirism.entity.minion;

/** Forge uses a float 1.2 multiplier for minion stats when the lord skill is enabled. */
public final class MinionStatsMultiplier {
    private MinionStatsMultiplier() {
    }

    public static float multiplier(boolean increasedStats) {
        return increasedStats ? 1.2F : 1.0F;
    }
}
