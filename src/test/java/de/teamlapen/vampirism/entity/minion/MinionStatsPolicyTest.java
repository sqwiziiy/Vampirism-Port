package de.teamlapen.vampirism.entity.minion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MinionStatsPolicyTest {
    @Test
    void disabledSkillUsesBaseStats() {
        assertEquals(1.0F, MinionStatsMultiplier.multiplier(false), 0.000001F);
    }

    @Test
    void enabledSkillUsesForgeMultiplier() {
        assertEquals(1.2F, MinionStatsMultiplier.multiplier(true), 0.000001F);
    }
}
