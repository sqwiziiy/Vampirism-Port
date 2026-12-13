package de.teamlapen.vampirism.items;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CrossbowArrowTintTest {
    @Test
    void arrowTipTintMatchesForgePaletteAndLeavesTheShaftUntinted() {
        assertEquals(0xFFFFFF, CrossbowArrowTint.getColor(0xFFFFFF, 1));
        assertEquals(0xFF2211, CrossbowArrowTint.getColor(0xFF2211, 1));
        assertEquals(0x7A0073, CrossbowArrowTint.getColor(0x7A0073, 1));
        assertEquals(0x0b4d42, CrossbowArrowTint.getColor(0x0b4d42, 1));
        assertEquals(0xFFFFFF, CrossbowArrowTint.getColor(0xFF2211, 0));
        assertEquals(0xFFFFFF, CrossbowArrowTint.getColor(0xFF2211, 2));
    }
}
