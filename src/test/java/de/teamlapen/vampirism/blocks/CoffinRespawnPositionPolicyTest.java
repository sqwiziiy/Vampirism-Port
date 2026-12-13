package de.teamlapen.vampirism.blocks;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static de.teamlapen.vampirism.blocks.CoffinRespawnPositionPolicy.Facing;
import static de.teamlapen.vampirism.blocks.CoffinRespawnPositionPolicy.Position;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoffinRespawnPositionPolicyTest {

    private static final int X = 20;
    private static final int Y = 70;
    private static final int Z = -11;

    @Test
    void verticalFootUsesForgeAdjacentExitForEveryFacing() {
        assertExit(Facing.NORTH, new Position(X + 0.5, Y + 0.5, Z + 1.5));
        assertExit(Facing.EAST, new Position(X - 0.5, Y + 0.5, Z + 0.5));
        assertExit(Facing.SOUTH, new Position(X + 0.5, Y + 0.5, Z - 0.5));
        assertExit(Facing.WEST, new Position(X + 1.5, Y + 0.5, Z + 0.5));
    }

    @Test
    void verticalHeadNormalizesToFootBeforeChoosingExit() {
        Optional<Position> resolved = CoffinRespawnPositionPolicy.resolve(
                true, false, true, true, X, Y, Z, Facing.NORTH);

        assertEquals(Optional.of(new Position(X + 0.5, Y - 0.5, Z + 1.5)), resolved);
    }

    @Test
    void horizontalHeadUsesSavedBlockCenterRegardlessOfFacing() {
        for (Facing facing : Facing.values()) {
            Optional<Position> resolved = CoffinRespawnPositionPolicy.resolve(
                    true, false, false, true, X, Y, Z, facing);

            assertEquals(Optional.of(new Position(X + 0.5, Y + 0.5, Z + 0.5)), resolved,
                    "horizontal facing " + facing);
        }
    }

    @Test
    void forcedAndNonCoffinPointsRemainUnhandledByCoffinResolver() {
        assertTrue(CoffinRespawnPositionPolicy.resolve(true, true, true, false, X, Y, Z, Facing.NORTH).isEmpty());
        assertTrue(CoffinRespawnPositionPolicy.resolve(false, false, true, false, X, Y, Z, Facing.NORTH).isEmpty());
    }

    private static void assertExit(Facing facing, Position expected) {
        assertEquals(Optional.of(expected), CoffinRespawnPositionPolicy.resolve(
                true, false, true, false, X, Y, Z, facing));
    }
}
