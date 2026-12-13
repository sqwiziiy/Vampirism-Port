package de.teamlapen.vampirism.client;

import de.teamlapen.vampirism.client.renderer.BloodVisionRenderRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloodVisionRenderRulesTest {
    @Test
    void colorRulesMatchForgeBloodPoisonAndGarlicPrecedence() {
        assertEquals(0xFF0000, BloodVisionRenderRules.entityColor(true, false, false, false));
        assertEquals(0xFF0000, BloodVisionRenderRules.entityColor(true, false, true, true));
        assertEquals(0x07FF07, BloodVisionRenderRules.entityColor(false, true, false, true));
        assertEquals(0x07FF07, BloodVisionRenderRules.entityColor(false, false, true, true));
        assertEquals(0xA0A0A0, BloodVisionRenderRules.entityColor(false, true, false, false));
        assertEquals(0xA0A0A0, BloodVisionRenderRules.entityColor(false, false, true, false));
        assertEquals(0xA0A0A0, BloodVisionRenderRules.entityColor(false, false, false, true));
    }

    @Test
    void rangeUsesForgeSquaredDistanceBoundary() {
        assertTrue(BloodVisionRenderRules.isWithinRange(1600.0, 1600.0));
        assertTrue(BloodVisionRenderRules.isWithinRange(1599.0, 1600.0));
        assertFalse(BloodVisionRenderRules.isWithinRange(1600.01, 1600.0));
    }

    @Test
    void outlineAlphaFadesByDistanceAndVisionProgress() {
        assertEquals(0, BloodVisionRenderRules.outlineAlpha(0, 1.0F));
        assertEquals(50, BloodVisionRenderRules.outlineAlpha(100, 1.0F));
        assertEquals(25, BloodVisionRenderRules.outlineAlpha(50, 1.0F));
        assertEquals(50, BloodVisionRenderRules.outlineAlpha(101, 1.0F));
        assertEquals(12, BloodVisionRenderRules.outlineAlpha(50, 0.5F));
        assertEquals(0, BloodVisionRenderRules.outlineAlpha(50, -1.0F));
        assertEquals(50, BloodVisionRenderRules.outlineAlpha(101, 2.0F));
    }
}
