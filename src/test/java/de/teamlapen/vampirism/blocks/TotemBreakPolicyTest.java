package de.teamlapen.vampirism.blocks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TotemBreakPolicyTest {
    @Test
    void protectedLoadedTotemPartRejectsUnauthorizedBreak() {
        assertFalse(TotemBreakPolicy.isAllowed(false, true, true, false));
    }

    @Test
    void allowedBreakClientPredictionAndMissingTileKeepForgeNullTileBehavior() {
        assertTrue(TotemBreakPolicy.isAllowed(false, true, true, true));
        assertTrue(TotemBreakPolicy.isAllowed(true, true, true, false));
        assertTrue(TotemBreakPolicy.isAllowed(false, true, false, false));
    }

    @Test
    void unrelatedBlocksAreUnaffected() {
        assertTrue(TotemBreakPolicy.isAllowed(false, false, false, false));
    }

    @Test
    void breakingTheBaseSuppressesUpperPartDropsInCreative() {
        assertFalse(TotemBreakPolicy.shouldDropUpperPart(true));
        assertTrue(TotemBreakPolicy.shouldDropUpperPart(false));
    }
}
