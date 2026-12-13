package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.api.entity.IEntityLeader;
import de.teamlapen.vampirism.entity.IEntityFollower;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public class DefendLeaderGoal<T extends Mob & IEntityFollower> extends TargetGoal {

    private final @NotNull T entity;
    private @Nullable LivingEntity attacker;
    private int timestamp;

    public DefendLeaderGoal(@NotNull T mob) {
        super(mob, false);
        this.entity = mob;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        IEntityLeader leader = this.entity.getLeader();
        if (leader == null) {
            return false;
        }
        this.attacker = leader.getRepresentingEntity().getLastHurtByMob();
        int lastHurtTimestamp = leader.getRepresentingEntity().getLastHurtByMobTimestamp();
        return lastHurtTimestamp != this.timestamp && this.canAttack(this.attacker, TargetingConditions.DEFAULT);
    }

    @Override
    public void start() {
        this.mob.setTarget(this.attacker);
        IEntityLeader leader = this.entity.getLeader();
        if (leader != null) {
            this.timestamp = leader.getRepresentingEntity().getLastHurtByMobTimestamp();
        }
        super.start();
    }
}
