package de.teamlapen.vampirism.client.renderer;

import org.junit.jupiter.api.Test;

import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoffinCameraAlignmentTest {

    @Test
    void alignsCameraEyeToF28ModelForAllVerticalFacings() {
        double headBlockY = 80.0;
        double playerY = headBlockY - 0.05;
        double interpolatedEyeHeight = 1.62;
        double modelOffset = CoffinPlayerRenderOffset.forSleepingPlayer(
                true, true, false, true, true, true, "north").y();
        double expectedModelEyeY = playerY
                + CoffinCameraAlignment.PLAYER_MODEL_Y_SCALE * (interpolatedEyeHeight + modelOffset);
        double vanillaCameraY = playerY + interpolatedEyeHeight
                + CoffinCameraAlignment.VANILLA_SLEEP_CAMERA_RAISE;

        for (String facing : new String[]{"north", "east", "south", "west"}) {
            OptionalDouble adjustment = CoffinCameraAlignment.yCorrection(
                    context(facing), interpolatedEyeHeight, modelOffset);

            assertTrue(adjustment.isPresent(), facing);
            assertEquals(-1.141, adjustment.getAsDouble(), 1.0E-9, facing);
            assertEquals(expectedModelEyeY, vanillaCameraY + adjustment.getAsDouble(), 1.0E-9, facing);
            assertTrue(vanillaCameraY + adjustment.getAsDouble() > headBlockY, facing);
            assertTrue(vanillaCameraY + adjustment.getAsDouble() < headBlockY + 1.0, facing);
        }
    }

    @Test
    void leavesOtherCameraAndSleepContextsUnchanged() {
        CoffinCameraAlignment.Context valid = context("north");
        assertNoAdjustment(new CoffinCameraAlignment.Context(false, true, true, true, false, true, true, true, "north"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, false, true, true, false, true, true, true, "north"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, true, false, true, false, true, true, true, "north"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, true, true, false, false, true, true, true, "north"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, true, true, true, true, true, true, true, "north"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, true, true, true, false, false, true, true, "north"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, true, true, true, false, true, false, true, "north"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, true, true, true, false, true, true, false, "north"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, true, true, true, false, true, false, false, "north"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, true, true, true, false, true, true, true, "up"));
        assertNoAdjustment(new CoffinCameraAlignment.Context(true, true, true, true, false, true, true, true, null));
        assertTrue(CoffinCameraAlignment.yCorrection(valid, 1.62, -0.80).isPresent());
    }

    @Test
    void wakingResetsWithoutStoredCameraState() {
        CoffinCameraAlignment.Context sleeping = context("east");
        CoffinCameraAlignment.Context awake = new CoffinCameraAlignment.Context(
                true, true, false, true, false, false, false, false, null);

        double firstSetup = CoffinCameraAlignment.yCorrection(sleeping, 1.62, -0.80).orElseThrow();
        assertFalse(CoffinCameraAlignment.yCorrection(awake, 1.62, -0.80).isPresent());
        double nextSleep = CoffinCameraAlignment.yCorrection(sleeping, 1.62, -0.80).orElseThrow();

        assertEquals(firstSetup, nextSleep, 0.0);
    }

    @Test
    void cameraCorrectionIsNotTheModelLocalOffsetAndRejectsInvalidNumbers() {
        double modelLocalOffset = CoffinPlayerRenderOffset.forSleepingPlayer(
                true, true, false, true, true, true, "south").y();
        double cameraCorrection = CoffinCameraAlignment.yCorrection(context("south"), 1.62, modelLocalOffset)
                .orElseThrow();

        assertEquals(-0.80, modelLocalOffset, 1.0E-9);
        assertEquals(-1.141, cameraCorrection, 1.0E-9);
        assertFalse(CoffinCameraAlignment.yCorrection(context("south"), Double.NaN, modelLocalOffset).isPresent());
        assertFalse(CoffinCameraAlignment.yCorrection(context("south"), 1.62, Double.POSITIVE_INFINITY).isPresent());
    }

    private static CoffinCameraAlignment.Context context(String facing) {
        return new CoffinCameraAlignment.Context(true, true, true, true, false, true, true, true, facing);
    }

    private static void assertNoAdjustment(CoffinCameraAlignment.Context context) {
        assertFalse(CoffinCameraAlignment.yCorrection(context, 1.62, -0.80).isPresent());
    }
}
