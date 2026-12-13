package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.IVillageCaptureEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

public class DefendVillageGoal<T extends PathfinderMob & IVillageCaptureEntity> extends TargetGoal {

    private final @NotNull T creature;
    private final @NotNull TargetingConditions entityPredicate;

    public DefendVillageGoal(@NotNull T creature) {
        super(creature, false, false);
        this.creature = creature;
        this.entityPredicate = TargetingConditions.forCombat()
                .selector(VampirismAPI.factionRegistry().getPredicate(creature.getFaction(), false))
                .ignoreInvisibilityTesting()
                // Forge leaves positive follow distances unbounded; the village AABB is the acquisition limit.
                .range(-1.0D);
    }

    @Override
    public boolean canUse() {
        if (!creature.isDefendingVillage()) {
            return false;
        }
        AABB targetArea = creature.getTargetVillageArea();
        if (targetArea == null) {
            return false;
        }
        this.targetMob = creature.level().getNearestEntity(LivingEntity.class, entityPredicate, this.mob,
                this.mob.getX(), this.mob.getY() + this.mob.getEyeHeight(), this.mob.getZ(), targetArea);
        return targetMob != null;
    }

    @Override
    public void start() {
        creature.setTarget(targetMob);
        super.start();
    }
}
