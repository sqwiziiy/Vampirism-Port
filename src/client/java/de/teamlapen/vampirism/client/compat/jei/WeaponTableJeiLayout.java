package de.teamlapen.vampirism.client.compat.jei;

/** Maps Weapon Table recipe ingredients into the 4x4 JEI grid using Forge's layout rules. */
final class WeaponTableJeiLayout {
    static final String TEXTURE_PATH = JeiTextureLayout.WEAPON_TABLE_PATH;
    static final int TEXTURE_U = JeiTextureLayout.WEAPON_TABLE_U;
    static final int TEXTURE_V = JeiTextureLayout.WEAPON_TABLE_V;
    static final int BACKGROUND_WIDTH = JeiTextureLayout.WEAPON_TABLE_WIDTH;
    static final int BACKGROUND_HEIGHT = JeiTextureLayout.WEAPON_TABLE_HEIGHT;
    static final int BACKGROUND_BOTTOM_PADDING = JeiTextureLayout.WEAPON_TABLE_BOTTOM_PADDING;

    static final int GRID_COLUMNS = 4;
    static final int GRID_ROWS = 4;
    static final int INPUT_SLOT_COUNT = GRID_COLUMNS * GRID_ROWS;
    static final int GRID_ORIGIN_X = 2;
    static final int GRID_ORIGIN_Y = 2;
    static final int GRID_PITCH = 19;
    static final int SLOT_SIZE = 18;

    static final int OUTPUT_X = 112;
    static final int OUTPUT_Y = 32;
    static final int LAVA_X = 83;
    static final int LAVA_Y = 13;
    static final int LAVA_ICON_SIZE = 16;

    private WeaponTableJeiLayout() {
    }

    static int xForSlot(int slotIndex) {
        return GRID_ORIGIN_X + (slotIndex % GRID_COLUMNS) * GRID_PITCH;
    }

    static int yForSlot(int slotIndex) {
        return GRID_ORIGIN_Y + (slotIndex / GRID_COLUMNS) * GRID_PITCH;
    }

    static int slotFor(int index, int width, int height, boolean shapeless) {
        if (shapeless) return index;
        if (width == 1) {
            return height == 1 ? 5 : (index * 4) + 1;
        }
        if (height == 1) return index + 4;
        if (width == 2) {
            int slot = index;
            if (index > 1) slot += 2;
            if (index > 3) slot += 2;
            if (index > 5) slot += 2;
            return slot;
        }
        if (height == 2 && width == 3 && index > 2) return index + 1;
        if (height == 2) return index;
        if (width == 3) {
            int slot = index;
            if (index > 2) slot++;
            if (index > 5) slot++;
            if (index > 8) slot++;
            return slot;
        }
        return index;
    }
}
