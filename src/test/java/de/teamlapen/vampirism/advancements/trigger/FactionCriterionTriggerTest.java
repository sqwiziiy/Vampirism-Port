package de.teamlapen.vampirism.advancements.trigger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FactionCriterionTriggerTest {

    @Test
    void revokesOnlyAHigherRequirementForTheSameFactionAndType() {
        assertTrue(AdvancementCriterionRevocationPolicy.shouldRevoke(
                "vampirism:vampire", AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 5,
                "vampirism:vampire", AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 3));
        assertFalse(AdvancementCriterionRevocationPolicy.shouldRevoke(
                "vampirism:vampire", AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 3,
                "vampirism:vampire", AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 3));
        assertFalse(AdvancementCriterionRevocationPolicy.shouldRevoke(
                "vampirism:vampire", AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 5,
                "vampirism:hunter", AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 3));
    }

    @Test
    void factionAndLordProgressUseSeparateRevocationTypes() {
        assertFalse(AdvancementCriterionRevocationPolicy.shouldRevoke(
                "vampirism:vampire", AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 5,
                "vampirism:vampire", AdvancementCriterionRevocationPolicy.LevelType.LORD, 3));
        assertTrue(AdvancementCriterionRevocationPolicy.shouldRevoke(
                null, AdvancementCriterionRevocationPolicy.LevelType.LORD, 2,
                null, AdvancementCriterionRevocationPolicy.LevelType.LORD, 1));
    }

    @Test
    void nullFactionRequirementIsNotTreatedAsAWildcard() {
        assertTrue(AdvancementCriterionRevocationPolicy.shouldRevoke(
                null, AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 5,
                null, AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 3));
        assertFalse(AdvancementCriterionRevocationPolicy.shouldRevoke(
                null, AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 5,
                "vampirism:vampire", AdvancementCriterionRevocationPolicy.LevelType.LEVEL, 3));
    }
}
