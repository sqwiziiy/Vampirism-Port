package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VampireVillageFogPolicyTest {

    @Test
    void registersOnlyForACompleteEnabledVampireControlledVillage() {
        assertTrue(VampireVillageFogPolicy.shouldRegister(true, true, false, true));
        assertFalse(VampireVillageFogPolicy.shouldRegister(false, true, false, true));
        assertFalse(VampireVillageFogPolicy.shouldRegister(true, false, false, true));
        assertFalse(VampireVillageFogPolicy.shouldRegister(true, true, true, true));
        assertFalse(VampireVillageFogPolicy.shouldRegister(true, true, false, false));
    }
}
