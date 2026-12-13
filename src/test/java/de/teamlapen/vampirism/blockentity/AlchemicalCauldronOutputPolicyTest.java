package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlchemicalCauldronOutputPolicyTest {
    @Test
    void resultCapacityChecksAvoidOverflowAndRejectFullOrInvalidOutput() {
        assertTrue(AlchemicalCauldronOutputPolicy.canAppend(0, 4, 64));
        assertTrue(AlchemicalCauldronOutputPolicy.canAppend(60, 4, 64));
        assertFalse(AlchemicalCauldronOutputPolicy.canAppend(61, 4, 64));
        assertFalse(AlchemicalCauldronOutputPolicy.canAppend(Integer.MAX_VALUE, 1, Integer.MAX_VALUE));
        assertFalse(AlchemicalCauldronOutputPolicy.canAppend(0, 0, 64));
    }
}
