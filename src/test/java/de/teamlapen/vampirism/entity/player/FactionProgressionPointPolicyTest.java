package de.teamlapen.vampirism.entity.player;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FactionProgressionPointPolicyTest {

    @Test
    void awardsConfiguredPointsForOneLevelStep() {
        assertEquals(2, FactionProgressionPointPolicy.calculateSkillPointDelta(4, 5, 2.0));
    }

    @Test
    void truncatesFractionalConfiguredRewardPerTransitionLikeForge() {
        assertEquals(1, FactionProgressionPointPolicy.calculateSkillPointDelta(4, 5, 1.5));
        assertEquals(3, FactionProgressionPointPolicy.calculateSkillPointDelta(4, 6, 1.5));
    }

    @Test
    void sameLevelChangeDoesNotAlterEarnedPoints() {
        assertEquals(0, FactionProgressionPointPolicy.calculateSkillPointDelta(14, 14, 2.0));
    }

    @Test
    void levelDecreaseUsesForgeSignedDelta() {
        assertEquals(-6, FactionProgressionPointPolicy.calculateSkillPointDelta(8, 5, 2.0));
        assertEquals(-4, FactionProgressionPointPolicy.calculateSkillPointDelta(8, 5, 1.5));
    }
}
