package de.teamlapen.vampirism.blockentity;

/** The face slot lists and inherited furnace insertion/extraction rules in the Forge cauldron. */
public final class AlchemicalCauldronSidedPolicy {
    public enum Face { UP, DOWN, WEST, NORTH, EAST, SOUTH, OTHER }

    private AlchemicalCauldronSidedPolicy() {
    }

    public static int[] slotsForFace(Face side) {
        if (side == Face.DOWN) {
            return new int[]{0, 1, 2};
        }
        if (side == Face.UP) {
            return new int[]{0};
        }
        if (side == Face.WEST) {
            return new int[]{1};
        }
        return new int[]{3};
    }

    /** Mirrors AbstractFurnaceBlockEntity.canPlaceItem for the Forge slot indices. */
    public static boolean canPlace(int slot, boolean candidateIsFuel, boolean candidateIsEmptyBucket,
                                   boolean currentSlotIsEmptyBucket) {
        if (slot == 2) {
            return false;
        }
        if (slot == 1) {
            return !candidateIsFuel && (!candidateIsEmptyBucket || currentSlotIsEmptyBucket);
        }
        return true;
    }

    /** Mirrors the inherited vanilla furnace bottom-face bucket exception. */
    public static boolean canTake(int slot, Face side, boolean stackIsWaterOrEmptyBucket) {
        return side != Face.DOWN || slot != 1 || stackIsWaterOrEmptyBucket;
    }
}
