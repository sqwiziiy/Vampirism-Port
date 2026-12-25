package de.teamlapen.vampirism.blockentity;

/** Selects raid feedback without changing the combat or capture rules. */
final class VillageRaidFeedbackPolicy {
    enum Side { ATTACKER, DEFENDER, NEUTRAL }

    private VillageRaidFeedbackPolicy() {}

    static Side side(boolean attacking, boolean defending) {
        return attacking ? Side.ATTACKER : defending ? Side.DEFENDER : Side.NEUTRAL;
    }

    static boolean shouldGlow(Side viewer, Side participant) {
        // A neutral viewer can identify both sides; no unrelated faction is highlighted.
        return participant != Side.NEUTRAL && viewer != participant;
    }

    record PhaseNotice(String translationKey, Integer remaining) {}

    static PhaseNotice finalPhaseNotice(Side viewer, int attackersRemaining, int defendersRemaining) {
        return switch (viewer) {
            case ATTACKER -> new PhaseNotice("text.vampirism.village.almost_captured", defendersRemaining);
            case DEFENDER -> new PhaseNotice("text.vampirism.village.defense_remaining", attackersRemaining);
            case NEUTRAL -> new PhaseNotice("text.vampirism.village.final_phase", null);
        };
    }
}
