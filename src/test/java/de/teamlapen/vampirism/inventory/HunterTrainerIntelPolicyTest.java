package de.teamlapen.vampirism.inventory;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HunterTrainerIntelPolicyTest {

    @Test
    void onlyTheCurrentRequiredIntelIsAccepted() {
        Optional<String> nextIntel = Optional.of("vampirism:hunter_intel_9");

        assertTrue(HunterTrainerIntelPolicy.accepts(nextIntel, "vampirism:hunter_intel_9"));
        assertFalse(HunterTrainerIntelPolicy.accepts(nextIntel, "vampirism:hunter_intel_8"));
        assertFalse(HunterTrainerIntelPolicy.accepts(nextIntel, "vampirism:hunter_intel_10"));
        assertFalse(HunterTrainerIntelPolicy.accepts(nextIntel, "othermod:hunter_intel_9"));
    }

    @Test
    void aMaximumLevelWithNoNextRequirementAcceptsNoIntel() {
        assertFalse(HunterTrainerIntelPolicy.accepts(Optional.<String>empty(), "vampirism:hunter_intel_14"));
    }
}
