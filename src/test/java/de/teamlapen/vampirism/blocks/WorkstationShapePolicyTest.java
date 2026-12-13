package de.teamlapen.vampirism.blocks;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static de.teamlapen.vampirism.blocks.WorkstationShapePolicy.Facing.EAST;
import static de.teamlapen.vampirism.blocks.WorkstationShapePolicy.Facing.NORTH;
import static de.teamlapen.vampirism.blocks.WorkstationShapePolicy.Facing.SOUTH;
import static de.teamlapen.vampirism.blocks.WorkstationShapePolicy.Facing.WEST;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WorkstationShapePolicyTest {

    private static final List<WorkstationShapePolicy.Box> WEAPON_NORTH = List.of(
            box(3, 0, 0, 13, 2, 8), box(4, 2, 1, 12, 3, 7), box(5, 3, 2, 11, 6, 6),
            box(3, 6, 0, 13, 9.5, 8), box(0, 1, 9, 7, 2, 16), box(0, 0, 9, 2, 1, 11),
            box(5, 0, 9, 7, 1, 11), box(0, 0, 14, 2, 1, 16), box(5, 0, 14, 7, 1, 16),
            box(0, 1, 9, 1, 7, 16), box(0, 1, 9, 7, 7, 10), box(0, 1, 15, 7, 7, 16),
            box(6, 1, 9, 7, 7, 16), box(10, 0, 11, 15, 3, 14), box(12, 3, 12, 13, 10, 13));

    private static final List<WorkstationShapePolicy.Box> HUNTER_NORTH = List.of(
            box(2, 10, 6, 8, 11, 14), box(2, 12, 6, 8, 13, 14), box(2, 11, 6, 3, 12, 14),
            box(3, 11, 6.5, 7.5, 12, 13.5), box(0, 8, 0, 16, 10, 16), box(1, 0, 12, 4, 8, 15),
            box(12, 0, 12, 15, 8, 15), box(12, 0, 1, 15, 8, 4), box(1, 0, 1, 4, 8, 4));

    private static final List<WorkstationShapePolicy.Box> HAMMER = List.of(
            box(7, 0, 9, 12, 3, 12), box(9, 3, 10, 10, 9.99, 11));

    @Test
    void weaponTableMatchesForgeComponentsForEveryFacing() {
        assertFacingGeometry(WEAPON_NORTH, WorkstationShapePolicy.weaponTable(NORTH), NORTH);
        assertFacingGeometry(WEAPON_NORTH, WorkstationShapePolicy.weaponTable(EAST), EAST);
        assertFacingGeometry(WEAPON_NORTH, WorkstationShapePolicy.weaponTable(SOUTH), SOUTH);
        assertFacingGeometry(WEAPON_NORTH, WorkstationShapePolicy.weaponTable(WEST), WEST);
    }

    @Test
    void hunterTableMatchesForgeComponentsForEveryVariantAndFacing() {
        Set<String> hammerVariants = Set.of("weapon", "weapon_cauldron", "weapon_potion", "complete");
        List<String> allVariants = List.of("simple", "weapon", "cauldron", "potion", "weapon_cauldron",
                "weapon_potion", "potion_cauldron", "complete");
        for (String variant : allVariants) {
            List<WorkstationShapePolicy.Box> north = new ArrayList<>(HUNTER_NORTH);
            if (hammerVariants.contains(variant)) {
                north.addAll(HAMMER);
            }
            for (WorkstationShapePolicy.Facing facing : WorkstationShapePolicy.Facing.values()) {
                assertFacingGeometry(north, WorkstationShapePolicy.hunterTable(variant, facing), facing,
                        variant + " / " + facing);
            }
        }
    }

    private static void assertFacingGeometry(List<WorkstationShapePolicy.Box> north,
                                             List<WorkstationShapePolicy.Box> actual,
                                             WorkstationShapePolicy.Facing facing) {
        assertFacingGeometry(north, actual, facing, facing.toString());
    }

    private static void assertFacingGeometry(List<WorkstationShapePolicy.Box> north,
                                             List<WorkstationShapePolicy.Box> actual,
                                             WorkstationShapePolicy.Facing facing, String context) {
        List<WorkstationShapePolicy.Box> expected = north.stream().map(box -> rotateByForgeConvention(box, facing)).toList();
        assertEquals(expected.size(), actual.size(), context + " component count");
        assertEquals(new HashSet<>(expected), new HashSet<>(actual), context + " exact component bounds");
    }

    private static WorkstationShapePolicy.Box rotateByForgeConvention(WorkstationShapePolicy.Box box,
                                                                       WorkstationShapePolicy.Facing facing) {
        return switch (facing) {
            case NORTH -> box;
            case EAST -> box(16 - box.maxZ(), box.minY(), box.minX(), 16 - box.minZ(), box.maxY(), box.maxX());
            case SOUTH -> box(16 - box.maxX(), box.minY(), 16 - box.maxZ(), 16 - box.minX(), box.maxY(), 16 - box.minZ());
            case WEST -> box(box.minZ(), box.minY(), 16 - box.maxX(), box.maxZ(), box.maxY(), 16 - box.minX());
        };
    }

    private static WorkstationShapePolicy.Box box(double minX, double minY, double minZ,
                                                  double maxX, double maxY, double maxZ) {
        return new WorkstationShapePolicy.Box(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
