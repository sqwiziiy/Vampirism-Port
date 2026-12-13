package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.api.entity.IEntityLeader;
import de.teamlapen.vampirism.entity.IEntityFollower;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.phys.AABB;

import java.util.function.Predicate;

public class FindLeaderGoal<T extends Mob & IEntityFollower, Z extends LivingEntity & IEntityLeader> extends Goal {
    private final T entity;
    private final TargetingConditions targetConditions;
    private Z leader;
    private final int randomInterval = reducedTickDelay(10);

    public FindLeaderGoal(T entity, Predicate<Z> leaderPredicate) {
        this.entity = entity;
        this.targetConditions = TargetingConditions.forNonCombat()
                .ignoreLineOfSight()
                .range(this.getFollowDistance())
                .selector((Predicate<LivingEntity>) (Object) leaderPredicate);
    }

    protected double getFollowDistance() {
        return this.entity.getAttributeValue(Attributes.FOLLOW_RANGE);
    }

    @Override
    public boolean canUse() {
        Z currentLeader = this.entity.getLeader();
        if (currentLeader != null && !currentLeader.isAlive()) {
            this.entity.setLeader(null);
            currentLeader = null;
        }
        if (currentLeader != null || (this.randomInterval > 0 && this.entity.getRandom().nextInt(this.randomInterval) != 0)) {
            return false;
        }
        this.findLeader();
        return this.leader != null;
    }

    @Override
    public void start() {
        this.entity.setLeader(this.leader);
        super.start();
    }

    protected AABB getTargetSearchArea(double targetDistance) {
        return this.entity.getBoundingBox().inflate(targetDistance, 4.0D, targetDistance);
    }

    @SuppressWarnings("unchecked")
    protected void findLeader() {
        this.leader = (Z) this.entity.level().getNearestEntity(
                this.entity.level().getEntitiesOfClass(LivingEntity.class,
                        this.getTargetSearchArea(this.getFollowDistance()),
                        IEntityLeader.class::isInstance),
                this.targetConditions, this.entity, this.entity.getX(), this.entity.getY(), this.entity.getZ());
    }
}
