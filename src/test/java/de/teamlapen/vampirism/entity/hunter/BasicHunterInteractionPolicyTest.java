package de.teamlapen.vampirism.entity.hunter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BasicHunterInteractionPolicyTest {

    @Test
    void consumesOnlyAnEligibleMainHandTrainingClick() {
        assertTrue(BasicHunterInteractionPolicy.shouldConsumeTrainingClick(true, false, true, true));
        assertFalse(BasicHunterInteractionPolicy.shouldConsumeTrainingClick(false, false, true, true));
        assertFalse(BasicHunterInteractionPolicy.shouldConsumeTrainingClick(true, true, true, true));
        assertFalse(BasicHunterInteractionPolicy.shouldConsumeTrainingClick(true, false, false, true));
        assertFalse(BasicHunterInteractionPolicy.shouldConsumeTrainingClick(true, false, true, false));
    }
}
