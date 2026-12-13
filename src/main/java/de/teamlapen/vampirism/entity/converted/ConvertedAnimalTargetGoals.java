package de.teamlapen.vampirism.entity.converted;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.world.VillageFactionRelations;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

import java.util.function.Predicate;

/** Adds the same vampire target policy used by the other dedicated converted animals. */
final class ConvertedAnimalTargetGoals {
    private ConvertedAnimalTargetGoals() {
    }

    static void register(PathfinderMob entity) {
        entity.targetSelector.addGoal(1, new HurtByTargetGoal(entity));
        entity.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(entity, net.minecraft.world.entity.player.Player.class,
                5, true, false,
                VampirismAPI.factionRegistry().getPredicate(VReference.VAMPIRE_FACTION, true, false, true, false, null)));
        Predicate<LivingEntity> vampireTargets = VampirismAPI.factionRegistry()
                .getPredicate(VReference.VAMPIRE_FACTION, false, false, false, false, null);
        entity.targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(entity, PathfinderMob.class, 5, true, false,
                target -> vampireTargets.test(target) && !VillageFactionRelations.shouldPreventFactionVillageCombat(entity, target)));
    }
}
