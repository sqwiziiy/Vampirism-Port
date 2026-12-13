package de.teamlapen.vampirism.blockentity;

/** Pure population and faction rules for the controlled-village villager spawn path. */
final class VillageVillagerSpawnPolicy {

    private VillageVillagerSpawnPolicy() {
    }

    static boolean shouldReplenish(int villagerCount, int maximumVillagers) {
        return villagerCount < maximumVillagers;
    }

    static boolean shouldSpawnConvertedVillager(boolean vampireOwned, boolean conversionRoll) {
        return vampireOwned && conversionRoll;
    }

    static boolean shouldHavePoisonousBlood(boolean hunterOwned) {
        return hunterOwned;
    }
}
