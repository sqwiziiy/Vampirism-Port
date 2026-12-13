package de.teamlapen.vampirism.entity.player;

/** Pure level-to-skill-point conversion shared by both playable factions. */
public final class FactionProgressionPointPolicy {

    private FactionProgressionPointPolicy() {
    }

    public static int calculateSkillPointDelta(int oldLevel, int newLevel, double pointsPerLevel) {
        return (int) ((newLevel - oldLevel) * pointsPerLevel);
    }
}
