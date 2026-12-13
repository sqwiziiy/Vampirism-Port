package de.teamlapen.vampirism.world.gen.structure.huntercamp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Maps a structure tent footprint to the same block states used by {@code TentItem.placeAt}.
 *
 * <p>The structure piece mirrors/rotates block states after {@code placeBlock} is called. This
 * helper returns the facing before those transforms, while POSITION is already the final value
 * because TentBlock only transforms FACING.</p>
 */
final class TentStructureLayout {
    private static final int SOUTH = 0;
    private static final int WEST = 1;
    private static final int NORTH = 2;
    private static final int EAST = 3;

    private TentStructureLayout() {
    }

    static List<Part> forPiece(int pieceDirection, int customMirror) {
        if (pieceDirection < SOUTH || pieceDirection > EAST) {
            throw new IllegalArgumentException("Unknown horizontal piece direction: " + pieceDirection);
        }
        if (customMirror != 1 && customMirror != 2) {
            throw new IllegalArgumentException("Expected tent mirror 1 or 2, got " + customMirror);
        }

        int xDiff = customMirror == 1 ? 2 : 0;
        List<LocalPart> localParts = List.of(
                new LocalPart(xDiff, 0),
                new LocalPart(1, 0),
                new LocalPart(1, 1),
                new LocalPart(xDiff, 1)
        );
        Set<Offset> footprint = new HashSet<>();
        Map<LocalPart, Offset> offsetsByLocalPart = new HashMap<>();
        for (LocalPart localPart : localParts) {
            Offset offset = structureOffset(pieceDirection, localPart.x(), localPart.z());
            footprint.add(offset);
            offsetsByLocalPart.put(localPart, offset);
        }
        if (footprint.size() != 4) {
            throw new IllegalStateException("Structure tent footprint must contain four unique blocks");
        }

        int playerFacing = findPlayerFacing(footprint);
        Map<Offset, ItemPart> itemParts = itemLayout(playerFacing);
        List<Part> result = new ArrayList<>(4);
        for (LocalPart localPart : localParts) {
            Offset offset = offsetsByLocalPart.get(localPart);
            ItemPart itemPart = itemParts.get(offset);
            if (itemPart == null) {
                throw new IllegalStateException("TentItem layout does not cover structure offset " + offset);
            }
            result.add(new Part(
                    localPart.x(),
                    localPart.z(),
                    inversePieceFacingTransform(itemPart.facing(), pieceDirection),
                    itemPart.position(),
                    offset.x() == 0 && offset.z() == 0,
                    offset.x(),
                    offset.z(),
                    itemPart.facing()
            ));
        }
        result.sort(Comparator.comparingInt(Part::localZ).thenComparingInt(Part::localX));
        if (result.stream().filter(Part::main).count() != 1) {
            throw new IllegalStateException("Structure tent layout must contain one main block");
        }
        return List.copyOf(result);
    }

    private static int findPlayerFacing(Set<Offset> footprint) {
        for (int facing = SOUTH; facing <= EAST; facing++) {
            if (itemLayout(facing).keySet().equals(footprint)) {
                return facing;
            }
        }
        throw new IllegalStateException("No TentItem facing matches structure footprint " + footprint);
    }

    /** Independent transcription of the coordinates and states in TentItem.placeAt. */
    private static Map<Offset, ItemPart> itemLayout(int facing) {
        int x1 = facing == SOUTH ? 1 : facing == NORTH ? -1 : 0;
        int z1 = facing == WEST ? 1 : facing == EAST ? -1 : 0;
        int x2 = facing == WEST || facing == NORTH ? -1 : 1;
        int z2 = facing == SOUTH || facing == WEST ? 1 : -1;
        int x3 = facing == WEST ? -1 : facing == EAST ? 1 : 0;
        int z3 = facing == SOUTH ? 1 : facing == NORTH ? -1 : 0;

        Map<Offset, ItemPart> result = new HashMap<>();
        result.put(new Offset(0, 0), new ItemPart(opposite(facing), 0));
        result.put(new Offset(x1, z1), new ItemPart(facing, 1));
        result.put(new Offset(x2, z2), new ItemPart(facing, 2));
        result.put(new Offset(x3, z3), new ItemPart(opposite(facing), 3));
        if (result.size() != 4) {
            throw new IllegalStateException("TentItem layout must contain four unique blocks");
        }
        return result;
    }

    /**
     * StructurePiece uses a 3x3 bounding box centered on the piece's saved position. Its
     * getWorldX/Z mappings for horizontal orientations are reproduced here to keep the test
     * oracle independent from Minecraft classes.
     */
    private static Offset structureOffset(int direction, int localX, int localZ) {
        return switch (direction) {
            case NORTH -> new Offset(localX - 1, 1 - localZ);
            case SOUTH -> new Offset(localX - 1, localZ - 1);
            case WEST -> new Offset(1 - localZ, localX - 1);
            case EAST -> new Offset(localZ - 1, localX - 1);
            default -> throw new IllegalArgumentException("Unknown horizontal piece direction: " + direction);
        };
    }

    /**
     * StructurePiece#placeBlock applies Mirror first and Rotation second. TentBlock mirrors and
     * rotates FACING, so apply the inverse order here to yield the requested final world facing.
     */
    private static int inversePieceFacingTransform(int worldFacing, int pieceDirection) {
        int rotationSteps = switch (pieceDirection) {
            case NORTH, SOUTH -> 0;
            case EAST, WEST -> 1;
            default -> throw new IllegalArgumentException("Unknown horizontal piece direction: " + pieceDirection);
        };
        boolean leftRightMirror = pieceDirection == SOUTH || pieceDirection == WEST;
        int beforeMirror = Math.floorMod(worldFacing - rotationSteps, 4);
        return leftRightMirror ? mirrorLeftRight(beforeMirror) : beforeMirror;
    }

    private static int mirrorLeftRight(int direction) {
        return direction == NORTH ? SOUTH : direction == SOUTH ? NORTH : direction;
    }

    private static int opposite(int direction) {
        return (direction + 2) % 4;
    }

    record Part(int localX, int localZ, int facingBeforePieceTransform, int position, boolean main,
                int worldOffsetX, int worldOffsetZ, int expectedWorldFacing) {
    }

    private record LocalPart(int x, int z) {
    }

    private record Offset(int x, int z) {
    }

    private record ItemPart(int facing, int position) {
    }
}
