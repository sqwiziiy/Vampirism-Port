package de.teamlapen.vampirism.blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Forge 1.20.1 workstation shape components, in 0..16 block coordinates. */
public final class WorkstationShapePolicy {

    private static final List<Box> WEAPON_TABLE_NORTH = List.of(
            new Box(3, 0, 0, 13, 2, 8),
            new Box(4, 2, 1, 12, 3, 7),
            new Box(5, 3, 2, 11, 6, 6),
            new Box(3, 6, 0, 13, 9.5, 8),
            new Box(0, 1, 9, 7, 2, 16),
            new Box(0, 0, 9, 2, 1, 11),
            new Box(5, 0, 9, 7, 1, 11),
            new Box(0, 0, 14, 2, 1, 16),
            new Box(5, 0, 14, 7, 1, 16),
            new Box(0, 1, 9, 1, 7, 16),
            new Box(0, 1, 9, 7, 7, 10),
            new Box(0, 1, 15, 7, 7, 16),
            new Box(6, 1, 9, 7, 7, 16),
            new Box(10, 0, 11, 15, 3, 14),
            new Box(12, 3, 12, 13, 10, 13));

    private static final List<Box> HUNTER_TABLE_NORTH = List.of(
            new Box(2, 10, 6, 8, 11, 14),
            new Box(2, 12, 6, 8, 13, 14),
            new Box(2, 11, 6, 3, 12, 14),
            new Box(3, 11, 6.5, 7.5, 12, 13.5),
            new Box(0, 8, 0, 16, 10, 16),
            new Box(1, 0, 12, 4, 8, 15),
            new Box(12, 0, 12, 15, 8, 15),
            new Box(12, 0, 1, 15, 8, 4),
            new Box(1, 0, 1, 4, 8, 4));

    private static final List<Box> HUNTER_TABLE_HAMMER = List.of(
            new Box(7, 0, 9, 12, 3, 12),
            new Box(9, 3, 10, 10, 9.99, 11));

    private static final Set<String> HAMMER_VARIANTS = Set.of(
            "weapon_cauldron", "weapon_potion", "complete", "weapon");

    private WorkstationShapePolicy() {
    }

    public static List<Box> weaponTable(Facing facing) {
        return rotate(WEAPON_TABLE_NORTH, facing);
    }

    public static List<Box> hunterTable(String variant, Facing facing) {
        List<Box> north = new ArrayList<>(HUNTER_TABLE_NORTH);
        if (HAMMER_VARIANTS.contains(variant)) {
            north.addAll(HUNTER_TABLE_HAMMER);
        }
        return rotate(north, facing);
    }

    private static List<Box> rotate(List<Box> north, Facing facing) {
        if (facing == Facing.NORTH) {
            return north;
        }
        return north.stream().map(box -> switch (facing) {
            case EAST -> new Box(16 - box.maxZ, box.minY, box.minX, 16 - box.minZ, box.maxY, box.maxX);
            case SOUTH -> new Box(16 - box.maxX, box.minY, 16 - box.maxZ, 16 - box.minX, box.maxY, 16 - box.minZ);
            case WEST -> new Box(box.minZ, box.minY, 16 - box.maxX, box.maxZ, box.maxY, 16 - box.minX);
            case NORTH -> box;
        }).toList();
    }

    public enum Facing {
        NORTH, EAST, SOUTH, WEST
    }

    public record Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
    }
}
