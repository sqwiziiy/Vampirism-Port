package de.teamlapen.vampirism.entity.hunter;

/** Keeps a client-side training-menu click from falling through to held-item use. */
final class BasicHunterInteractionPolicy {

    private BasicHunterInteractionPolicy() {
    }

    static boolean shouldConsumeTrainingClick(boolean alive, boolean sneaking, boolean mainHand,
                                              boolean trainingAvailable) {
        return alive && !sneaking && mainHand && trainingAvailable;
    }
}
