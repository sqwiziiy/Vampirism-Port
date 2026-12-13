package de.teamlapen.vampirism.items;

/** Pure tint-index mapping shared by the item color provider and focused tests. */
public final class CrossbowArrowTint {
    private CrossbowArrowTint() {
    }

    public static int getColor(int typeColor, int tintIndex) {
        return tintIndex == 1 ? typeColor : 0xFFFFFF;
    }
}
