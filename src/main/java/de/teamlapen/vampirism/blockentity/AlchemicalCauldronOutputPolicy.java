package de.teamlapen.vampirism.blockentity;

/** Overflow-safe result-slot capacity check shared by the cauldron and JVM tests. */
public final class AlchemicalCauldronOutputPolicy {
    private AlchemicalCauldronOutputPolicy() {
    }

    public static boolean canAppend(int existingCount, int resultCount, int maxCount) {
        return existingCount >= 0 && resultCount > 0 && maxCount >= existingCount
                && resultCount <= maxCount - existingCount;
    }
}
