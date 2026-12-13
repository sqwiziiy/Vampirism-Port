package de.teamlapen.vampirism.client.compat.jei;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponTableJeiLayoutTest {
    @Test
    void fourByFourAndShapelessRecipesUseAllGridSlotsInOrder() {
        assertArrayEquals(range(0, 16), map(4, 4, false, 16));
        assertArrayEquals(range(0, 16), map(4, 4, true, 16));
    }

    @Test
    void narrowAndShortShapedRecipesFollowForgeSlotMapping() {
        assertArrayEquals(new int[]{5}, map(1, 1, false, 1));
        assertArrayEquals(new int[]{1, 5}, map(1, 2, false, 2));
        assertArrayEquals(new int[]{1, 5, 9}, map(1, 3, false, 3));
        assertArrayEquals(new int[]{1, 5, 9, 13}, map(1, 4, false, 4));
        assertArrayEquals(new int[]{4, 5}, map(2, 1, false, 2));
        assertArrayEquals(new int[]{4, 5, 6, 7}, map(4, 1, false, 4));
    }

    @Test
    void twoAndThreeWideRecipesRetainForgeRowsAndGaps() {
        assertArrayEquals(range(0, 12), map(4, 3, false, 12));
        assertArrayEquals(new int[]{0, 1, 4, 5}, map(2, 2, false, 4));
        assertArrayEquals(new int[]{0, 1, 4, 5, 8, 9}, map(2, 3, false, 6));
        assertArrayEquals(new int[]{0, 1, 4, 5, 8, 9, 12, 13}, map(2, 4, false, 8));
        assertArrayEquals(new int[]{0, 1, 2, 4, 5, 6}, map(3, 2, false, 6));
        assertArrayEquals(new int[]{0, 1, 2, 4, 5, 6, 8, 9, 10}, map(3, 3, false, 9));
        assertArrayEquals(new int[]{0, 1, 2, 4, 5, 6, 8, 9, 10, 12, 13, 14}, map(3, 4, false, 12));
    }

    @Test
    void everyMappedIndexFitsTheSixteenSlotGrid() {
        for (int width = 1; width <= 4; width++) {
            for (int height = 1; height <= 4; height++) {
                for (int index = 0; index < width * height; index++) {
                    int slot = WeaponTableJeiLayout.slotFor(index, width, height, false);
                    assertTrue(slot >= 0 && slot < 16, "invalid slot for " + width + "x" + height + " ingredient " + index);
                }
            }
        }
    }

    @Test
    void forgeCropGridAndAuxiliaryIconsFitWithoutOverlap() {
        assertEquals(4, WeaponTableJeiLayout.GRID_COLUMNS);
        assertEquals(4, WeaponTableJeiLayout.GRID_ROWS);
        for (int first = 0; first < WeaponTableJeiLayout.INPUT_SLOT_COUNT; first++) {
            int firstX = WeaponTableJeiLayout.xForSlot(first);
            int firstY = WeaponTableJeiLayout.yForSlot(first);
            assertTrue(firstX >= 0 && firstY >= 0);
            assertTrue(firstX + WeaponTableJeiLayout.SLOT_SIZE <= WeaponTableJeiLayout.BACKGROUND_WIDTH);
            assertTrue(firstY + WeaponTableJeiLayout.SLOT_SIZE <= WeaponTableJeiLayout.BACKGROUND_HEIGHT);
            for (int second = first + 1; second < WeaponTableJeiLayout.INPUT_SLOT_COUNT; second++) {
                int secondX = WeaponTableJeiLayout.xForSlot(second);
                int secondY = WeaponTableJeiLayout.yForSlot(second);
                assertFalse(overlaps(firstX, firstY, secondX, secondY),
                        "input slot backgrounds overlap at indices " + first + " and " + second);
            }
        }

        assertEquals(2, WeaponTableJeiLayout.xForSlot(0));
        assertEquals(2, WeaponTableJeiLayout.yForSlot(0));
        assertEquals(59, WeaponTableJeiLayout.xForSlot(15));
        assertEquals(59, WeaponTableJeiLayout.yForSlot(15));
        assertTrue(WeaponTableJeiLayout.OUTPUT_X + WeaponTableJeiLayout.SLOT_SIZE <= WeaponTableJeiLayout.BACKGROUND_WIDTH);
        assertTrue(WeaponTableJeiLayout.OUTPUT_Y + WeaponTableJeiLayout.SLOT_SIZE <= WeaponTableJeiLayout.BACKGROUND_HEIGHT);
        assertTrue(WeaponTableJeiLayout.LAVA_X + WeaponTableJeiLayout.LAVA_ICON_SIZE <= WeaponTableJeiLayout.OUTPUT_X);
        assertEquals(110, WeaponTableJeiLayout.BACKGROUND_HEIGHT + WeaponTableJeiLayout.BACKGROUND_BOTTOM_PADDING);
    }

    private static boolean overlaps(int firstX, int firstY, int secondX, int secondY) {
        return firstX < secondX + WeaponTableJeiLayout.SLOT_SIZE
                && firstX + WeaponTableJeiLayout.SLOT_SIZE > secondX
                && firstY < secondY + WeaponTableJeiLayout.SLOT_SIZE
                && firstY + WeaponTableJeiLayout.SLOT_SIZE > secondY;
    }

    private static int[] map(int width, int height, boolean shapeless, int count) {
        int[] result = new int[count];
        for (int i = 0; i < count; i++) result[i] = WeaponTableJeiLayout.slotFor(i, width, height, shapeless);
        return result;
    }

    private static int[] range(int start, int count) {
        int[] result = new int[count];
        for (int i = 0; i < count; i++) result[i] = start + i;
        return result;
    }
}
