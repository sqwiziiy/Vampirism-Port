package de.teamlapen.vampirism.entity.ai.goals;

/** Narrow modifier exposed by the vanilla nearest-attackable target goal mixin. */
public interface NearestTargetGoalModifier {
    Class<?> vampirism$getTargetType();

    void vampirism$ignoreVampires();

    void vampirism$ignoreFactionEntities();
}
