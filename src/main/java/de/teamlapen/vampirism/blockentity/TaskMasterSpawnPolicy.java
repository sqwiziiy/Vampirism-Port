package de.teamlapen.vampirism.blockentity;

/** Pure policy helpers shared by the village TaskMaster spawn path and unit tests. */
public final class TaskMasterSpawnPolicy {

    private TaskMasterSpawnPolicy() {
    }

    public static boolean isEligibleVillage(boolean complete,
                                            boolean insideVillage,
                                            boolean disabled,
                                            boolean removed,
                                            boolean hasFactionOwner,
                                            boolean capturing) {
        return complete && insideVillage && !disabled && !removed && hasFactionOwner && !capturing;
    }

    /** Mirrors Forge's 1-in-6 attempt below the village population cap, guaranteed at/above it. */
    public static boolean shouldAttemptSpawn(int villagerCount, int maximumVillagers, int oneInSixRoll) {
        if (oneInSixRoll < 0 || oneInSixRoll >= 6) {
            throw new IllegalArgumentException("oneInSixRoll must be in [0, 5]");
        }
        return villagerCount >= maximumVillagers || oneInSixRoll == 0;
    }
}
