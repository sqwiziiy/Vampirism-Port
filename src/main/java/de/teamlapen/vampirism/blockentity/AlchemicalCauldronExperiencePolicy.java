package de.teamlapen.vampirism.blockentity;

/** Vanilla 1.20.1 furnace XP rounding for one recipe's completed cook count. */
public final class AlchemicalCauldronExperiencePolicy {
    private AlchemicalCauldronExperiencePolicy() {
    }

    public static int rollExperience(int cookCount, float experiencePerCook, double randomSample) {
        if (cookCount <= 0) {
            return 0;
        }
        float total = cookCount * experiencePerCook;
        int whole = (int) Math.floor(total);
        float fractional = total - whole;
        if (fractional != 0.0F && randomSample < fractional) {
            whole++;
        }
        return whole;
    }
}
