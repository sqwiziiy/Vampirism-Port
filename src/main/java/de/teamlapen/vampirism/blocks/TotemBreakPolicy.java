package de.teamlapen.vampirism.blocks;

/** Pure decision matching Forge's nullable TotemBlockEntity break guard. */
public final class TotemBreakPolicy {
    private TotemBreakPolicy() {
    }

    public static boolean isAllowed(boolean clientSide, boolean totemPart, boolean hasTotemData, boolean mayRemove) {
        return clientSide || !totemPart || !hasTotemData || mayRemove;
    }

    /** Forge passes willHarvest to the upper totem part and suppresses its drop in Creative. */
    public static boolean shouldDropUpperPart(boolean instabuild) {
        return !instabuild;
    }
}
