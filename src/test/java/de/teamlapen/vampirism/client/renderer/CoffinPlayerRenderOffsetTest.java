package de.teamlapen.vampirism.client.renderer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoffinPlayerRenderOffsetTest {

    @Test
    void correctsTheLocalVerticalAxisForAllFourFacings() {
        for (String facing : new String[]{"north", "east", "south", "west"}) {
            CoffinPlayerRenderOffset.Offset offset = CoffinPlayerRenderOffset.forSleepingPlayer(
                    true, true, false, true, true, true, facing);

            assertEquals(0.0, offset.x(), 1.0E-9, facing);
            assertEquals(-0.80, offset.y(), 1.0E-9, facing);
            assertEquals(0.0, offset.z(), 1.0E-9, facing);
        }
    }

    @Test
    void leavesOtherEntitiesPosesAndCoffinOrientationsUnchanged() {
        assertNoOffset(false, true, false, true, true, true, "north"); // non-player
        assertNoOffset(true, false, false, true, true, true, "north"); // not sleeping
        assertNoOffset(true, true, true, true, true, true, "north"); // spectator
        assertNoOffset(true, true, false, false, true, true, "north"); // vanilla sleep pose
        assertNoOffset(true, true, false, true, false, false, "north"); // ordinary bed
        assertNoOffset(true, true, false, true, true, false, "north"); // horizontal coffin
        assertNoOffset(true, true, false, true, true, true, "up"); // invalid facing
        assertNoOffset(true, true, false, true, true, true, null); // missing facing
    }

    @Test
    void keepsTheScaledStandingModelInsideTheTwoBlockVerticalEnvelope() {
        double renderOriginFromHeadBlock = -0.05;
        double renderScaleY = 0.95;
        double standingModelHeight = 1.8;
        double translatedOrigin = renderOriginFromHeadBlock
                + CoffinPlayerRenderOffset.forSleepingPlayer(
                        true, true, false, true, true, true, "north").y() * renderScaleY;

        assertTrue(translatedOrigin > -1.0);
        assertTrue(translatedOrigin + standingModelHeight * renderScaleY < 1.0);
    }

    private static void assertNoOffset(
            boolean player,
            boolean sleeping,
            boolean spectator,
            boolean standingPose,
            boolean coffin,
            boolean verticalCoffin,
            String facing
    ) {
        assertEquals(new CoffinPlayerRenderOffset.Offset(0.0, 0.0, 0.0),
                CoffinPlayerRenderOffset.forSleepingPlayer(
                        player, sleeping, spectator, standingPose, coffin, verticalCoffin, facing));
    }
}
