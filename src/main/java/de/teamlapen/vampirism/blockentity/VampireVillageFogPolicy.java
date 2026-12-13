package de.teamlapen.vampirism.blockentity;

/** Pure ownership/state rule for the permanent Vampire-village fog area. */
final class VampireVillageFogPolicy {

    private VampireVillageFogPolicy() {
    }

    static boolean shouldRegister(boolean complete, boolean insideVillage, boolean disabled, boolean vampireOwned) {
        return complete && insideVillage && !disabled && vampireOwned;
    }
}
