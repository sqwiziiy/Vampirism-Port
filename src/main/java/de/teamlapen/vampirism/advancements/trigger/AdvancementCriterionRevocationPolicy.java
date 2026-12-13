package de.teamlapen.vampirism.advancements.trigger;

import java.util.Objects;

/** Pure selection rule for revoking incomplete faction progression criteria. */
public final class AdvancementCriterionRevocationPolicy {
    private AdvancementCriterionRevocationPolicy() {
    }

    public enum LevelType {
        LEVEL,
        LORD
    }

    public static boolean shouldRevoke(String criterionFactionId, LevelType criterionType, int criterionLevel,
                                       String currentFactionId, LevelType currentType, int newLevel) {
        return Objects.equals(criterionFactionId, currentFactionId)
                && criterionType == currentType
                && criterionLevel > newLevel;
    }
}
