package de.teamlapen.vampirism.world.gen.structure.huntercamp;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TentStructureLayoutTest {
    private static final int SOUTH = 0;
    private static final int WEST = 1;
    private static final int NORTH = 2;
    private static final int EAST = 3;

    @Test
    void allEightPieceDirectionAndMirrorCasesMatchIndependentTentItemLayout() {
        for (int pieceDirection = SOUTH; pieceDirection <= EAST; pieceDirection++) {
            for (int mirror : List.of(1, 2)) {
                List<TentStructureLayout.Part> actual = TentStructureLayout.forPiece(pieceDirection, mirror);
                Set<Offset> footprint = structureFootprint(pieceDirection, mirror);
                int playerFacing = findReferenceFacing(footprint);
                Map<Offset, ExpectedPart> reference = referenceTentItemLayout(playerFacing);
                Map<Offset, TentStructureLayout.Part> actualByOffset = new HashMap<>();

                assertEquals(4, actual.size(), "direction=" + pieceDirection + " mirror=" + mirror);
                for (TentStructureLayout.Part part : actual) {
                    Offset offset = structureOffset(pieceDirection, part.localX(), part.localZ());
                    assertEquals(new Offset(part.worldOffsetX(), part.worldOffsetZ()), offset,
                            "reported world offset must follow StructurePiece coordinates");
                    assertTrue(actualByOffset.put(offset, part) == null, "duplicate world block " + offset);
                }
                assertEquals(footprint, actualByOffset.keySet());
                assertEquals(1, actual.stream().filter(TentStructureLayout.Part::main).count());

                for (Map.Entry<Offset, ExpectedPart> entry : reference.entrySet()) {
                    TentStructureLayout.Part part = actualByOffset.get(entry.getKey());
                    ExpectedPart expected = entry.getValue();
                    assertEquals(expected.facing(), part.expectedWorldFacing(), stateContext(pieceDirection, mirror, entry.getKey()));
                    assertEquals(expected.position(), part.position(), stateContext(pieceDirection, mirror, entry.getKey()));
                    assertEquals(expected.facing(), applyPieceStateTransform(part.facingBeforePieceTransform(), pieceDirection),
                            "placeBlock final facing: " + stateContext(pieceDirection, mirror, entry.getKey()));
                    assertEquals(expected.position(), part.position(), "POSITION is not transformed by TentBlock.rotate/mirror");
                    assertEquals(expected.position() == 0, part.main(), "main is the TentItem origin block");
                }
            }
        }
    }

    @Test
    void f22SampleAWithSouthPieceAndMirrorTwoGetsCanonicalNorthFacingLayout() {
        Map<Offset, TentStructureLayout.Part> actual = actualByWorldOffset(SOUTH, 2);

        assertCanonical(actual, SOUTH, new Offset(-1, -1), NORTH, 2, false);
        assertCanonical(actual, SOUTH, new Offset(0, -1), SOUTH, 3, false);
        assertCanonical(actual, SOUTH, new Offset(-1, 0), NORTH, 1, false);
        assertCanonical(actual, SOUTH, new Offset(0, 0), SOUTH, 0, true);
    }

    @Test
    void f22SampleBWithWestPieceAndMirrorOneGetsCanonicalSouthFacingLayout() {
        Map<Offset, TentStructureLayout.Part> actual = actualByWorldOffset(WEST, 1);

        assertCanonical(actual, WEST, new Offset(0, 0), NORTH, 0, true);
        assertCanonical(actual, WEST, new Offset(1, 0), SOUTH, 1, false);
        assertCanonical(actual, WEST, new Offset(1, 1), SOUTH, 2, false);
        assertCanonical(actual, WEST, new Offset(0, 1), NORTH, 3, false);
    }

    private static void assertCanonical(Map<Offset, TentStructureLayout.Part> actual, int pieceDirection, Offset offset,
                                        int facing, int position, boolean main) {
        TentStructureLayout.Part part = actual.get(offset);
        assertTrue(part != null, "missing block at " + offset);
        assertEquals(facing, part.expectedWorldFacing(), "world facing at " + offset);
        assertEquals(position, part.position(), "position at " + offset);
        assertEquals(main, part.main(), "main block at " + offset);
        assertEquals(facing, applyPieceStateTransform(part.facingBeforePieceTransform(), pieceDirection),
                "pretransformed facing at " + offset);
    }

    private static Map<Offset, TentStructureLayout.Part> actualByWorldOffset(int pieceDirection, int mirror) {
        Map<Offset, TentStructureLayout.Part> result = new HashMap<>();
        for (TentStructureLayout.Part part : TentStructureLayout.forPiece(pieceDirection, mirror)) {
            result.put(new Offset(part.worldOffsetX(), part.worldOffsetZ()), part);
        }
        return result;
    }

    private static Set<Offset> structureFootprint(int pieceDirection, int mirror) {
        int xDiff = mirror == 1 ? 2 : 0;
        Set<Offset> result = new HashSet<>();
        for (int[] local : new int[][]{{xDiff, 0}, {1, 0}, {1, 1}, {xDiff, 1}}) {
            result.add(structureOffset(pieceDirection, local[0], local[1]));
        }
        return result;
    }

    private static Offset structureOffset(int direction, int localX, int localZ) {
        return switch (direction) {
            case NORTH -> new Offset(localX - 1, 1 - localZ);
            case SOUTH -> new Offset(localX - 1, localZ - 1);
            case WEST -> new Offset(1 - localZ, localX - 1);
            case EAST -> new Offset(localZ - 1, localX - 1);
            default -> throw new AssertionError("Unexpected direction " + direction);
        };
    }

    private static int findReferenceFacing(Set<Offset> footprint) {
        for (int facing = SOUTH; facing <= EAST; facing++) {
            if (referenceTentItemLayout(facing).keySet().equals(footprint)) {
                return facing;
            }
        }
        throw new AssertionError("No TentItem facing matches " + footprint);
    }

    /** Independent transcription of the published TentItem.placeAt equations. */
    private static Map<Offset, ExpectedPart> referenceTentItemLayout(int facing) {
        int x1 = facing == SOUTH ? 1 : facing == NORTH ? -1 : 0;
        int z1 = facing == WEST ? 1 : facing == EAST ? -1 : 0;
        int x2 = facing == WEST || facing == NORTH ? -1 : 1;
        int z2 = facing == SOUTH || facing == WEST ? 1 : -1;
        int x3 = facing == WEST ? -1 : facing == EAST ? 1 : 0;
        int z3 = facing == SOUTH ? 1 : facing == NORTH ? -1 : 0;

        Map<Offset, ExpectedPart> result = new HashMap<>();
        result.put(new Offset(0, 0), new ExpectedPart(opposite(facing), 0));
        result.put(new Offset(x1, z1), new ExpectedPart(facing, 1));
        result.put(new Offset(x2, z2), new ExpectedPart(facing, 2));
        result.put(new Offset(x3, z3), new ExpectedPart(opposite(facing), 3));
        assertEquals(4, result.size());
        return result;
    }

    /** Mirrors and rotations from StructurePiece.setOrientation/placeBlock, in vanilla order. */
    private static int applyPieceStateTransform(int facing, int pieceDirection) {
        int mirrored = pieceDirection == SOUTH || pieceDirection == WEST ? mirrorLeftRight(facing) : facing;
        int rotationSteps = pieceDirection == EAST || pieceDirection == WEST ? 1 : 0;
        return Math.floorMod(mirrored + rotationSteps, 4);
    }

    private static int mirrorLeftRight(int facing) {
        return facing == NORTH ? SOUTH : facing == SOUTH ? NORTH : facing;
    }

    private static int opposite(int facing) {
        return (facing + 2) % 4;
    }

    private static String stateContext(int direction, int mirror, Offset offset) {
        return "pieceDirection=" + direction + " mirror=" + mirror + " worldOffset=" + offset;
    }

    private record Offset(int x, int z) {
    }

    private record ExpectedPart(int facing, int position) {
    }
}
