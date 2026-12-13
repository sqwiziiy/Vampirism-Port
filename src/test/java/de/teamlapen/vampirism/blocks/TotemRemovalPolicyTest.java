package de.teamlapen.vampirism.blocks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TotemRemovalPolicyTest {
    @Test
    void creativeRemovalIsAllowedBeforeFactionAndAliveChecks() {
        assertTrue(TotemRemovalPolicy.canRemove(true, false, false, false, true, true));
    }

    @Test
    void controllerCanRemoveUnlessAnotherFactionIsCapturing() {
        assertTrue(TotemRemovalPolicy.canRemove(false, true, true, false, true, false));
        assertFalse(TotemRemovalPolicy.canRemove(false, true, true, true, true, true));
    }

    @Test
    void capturingFactionCanRemoveOnlyAnUncontrolledTotem() {
        assertTrue(TotemRemovalPolicy.canRemove(false, true, false, true, false, true));
        assertFalse(TotemRemovalPolicy.canRemove(false, true, false, true, true, true));
    }

    @Test
    void unrelatedFactionCannotRemoveAnOwnedOrCapturedTotem() {
        assertFalse(TotemRemovalPolicy.canRemove(false, true, false, false, true, false));
        assertFalse(TotemRemovalPolicy.canRemove(false, true, false, false, false, true));
    }

    @Test
    void unclaimedTotemCanBeRemovedByAnyLivingPlayer() {
        assertTrue(TotemRemovalPolicy.canRemove(false, true, true, true, false, false));
        assertTrue(TotemRemovalPolicy.canRemove(false, true, false, false, false, false));
        assertFalse(TotemRemovalPolicy.canRemove(false, false, true, true, false, false));
    }
}
