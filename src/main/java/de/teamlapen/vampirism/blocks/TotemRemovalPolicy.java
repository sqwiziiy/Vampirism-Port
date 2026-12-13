package de.teamlapen.vampirism.blocks;

/** Pure faction/ownership decision matching Forge TotemBlockEntity.canPlayerRemoveBlock. */
public final class TotemRemovalPolicy {
    private TotemRemovalPolicy() {
    }

    public static boolean canRemove(boolean instabuild, boolean playerAlive,
                                    boolean sameControllingFaction, boolean sameCapturingFaction,
                                    boolean controllingFactionPresent, boolean capturingFactionPresent) {
        if (instabuild) {
            return true;
        }
        if (!playerAlive) {
            return false;
        }
        if (sameControllingFaction) {
            return !capturingFactionPresent;
        }
        if (sameCapturingFaction) {
            return !controllingFactionPresent;
        }
        return !controllingFactionPresent && !capturingFactionPresent;
    }
}
