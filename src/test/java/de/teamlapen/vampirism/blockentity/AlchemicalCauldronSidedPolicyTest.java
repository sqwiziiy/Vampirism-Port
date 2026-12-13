package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlchemicalCauldronSidedPolicyTest {
    @Test
    void sixFaceSlotListsMatchForgeWorldDirections() {
        assertArrayEquals(new int[]{0}, AlchemicalCauldronSidedPolicy.slotsForFace(AlchemicalCauldronSidedPolicy.Face.UP));
        assertArrayEquals(new int[]{0, 1, 2}, AlchemicalCauldronSidedPolicy.slotsForFace(AlchemicalCauldronSidedPolicy.Face.DOWN));
        assertArrayEquals(new int[]{1}, AlchemicalCauldronSidedPolicy.slotsForFace(AlchemicalCauldronSidedPolicy.Face.WEST));
        assertArrayEquals(new int[]{3}, AlchemicalCauldronSidedPolicy.slotsForFace(AlchemicalCauldronSidedPolicy.Face.NORTH));
        assertArrayEquals(new int[]{3}, AlchemicalCauldronSidedPolicy.slotsForFace(AlchemicalCauldronSidedPolicy.Face.EAST));
        assertArrayEquals(new int[]{3}, AlchemicalCauldronSidedPolicy.slotsForFace(AlchemicalCauldronSidedPolicy.Face.SOUTH));
        assertArrayEquals(new int[]{3}, AlchemicalCauldronSidedPolicy.slotsForFace(AlchemicalCauldronSidedPolicy.Face.OTHER));
    }

    @Test
    void inheritedFurnaceInsertionRulesRemainSlotSpecific() {
        assertFalse(AlchemicalCauldronSidedPolicy.canPlace(2, false, false, false));
        assertFalse(AlchemicalCauldronSidedPolicy.canPlace(1, true, false, false));
        assertFalse(AlchemicalCauldronSidedPolicy.canPlace(1, false, true, false));
        assertTrue(AlchemicalCauldronSidedPolicy.canPlace(1, false, true, true));
        assertTrue(AlchemicalCauldronSidedPolicy.canPlace(1, false, false, false));
        assertTrue(AlchemicalCauldronSidedPolicy.canPlace(3, false, false, false));
    }

    @Test
    void inheritedBottomExtractionOnlyRestrictsSlotOneBuckets() {
        assertFalse(AlchemicalCauldronSidedPolicy.canTake(1, AlchemicalCauldronSidedPolicy.Face.DOWN, false));
        assertTrue(AlchemicalCauldronSidedPolicy.canTake(1, AlchemicalCauldronSidedPolicy.Face.DOWN, true));
        assertTrue(AlchemicalCauldronSidedPolicy.canTake(0, AlchemicalCauldronSidedPolicy.Face.DOWN, false));
        assertTrue(AlchemicalCauldronSidedPolicy.canTake(2, AlchemicalCauldronSidedPolicy.Face.DOWN, false));
        assertTrue(AlchemicalCauldronSidedPolicy.canTake(1, AlchemicalCauldronSidedPolicy.Face.WEST, false));
    }

    @Test
    void blockEntityUsesThePolicyForAllWorldlyContainerHooks() throws IOException {
        String source = Files.readString(Path.of(
                "src/main/java/de/teamlapen/vampirism/blockentity/AlchemicalCauldronBlockEntity.java"));

        assertTrue(source.contains("implements WorldlyContainer"));
        assertTrue(source.contains("AlchemicalCauldronSidedPolicy.slotsForFace(toSidedPolicyFace(side))"));
        assertTrue(source.contains("return canPlaceItem(slot, stack);"));
        assertTrue(source.contains("AlchemicalCauldronSidedPolicy.canTake(slot, toSidedPolicyFace(side)"));
    }
}
