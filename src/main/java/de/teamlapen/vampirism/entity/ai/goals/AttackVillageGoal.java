package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.IVillageCaptureEntity;
import de.teamlapen.vampirism.entity.VampirismEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

public class AttackVillageGoal<T extends VampirismEntity & IVillageCaptureEntity> extends TargetGoal {

    private final @NotNull T attacker;
    private final @NotNull TargetingConditions entityPredicate;

    public AttackVillageGoal(@NotNull T creature) {
        super(creature, false, false);
        this.attacker = creature;
        this.entityPredicate = TargetingConditions.forCombat()
                .selector(VampirismAPI.factionRegistry().getPredicate(attacker.getFaction(), false))
                .ignoreInvisibilityTesting()
                // Forge leaves positive follow distances unbounded; the village AABB is the acquisition limit.
                .range(-1.0D);
    }

    @Override
    public boolean canUse() {
        if (!attacker.isAttackingVillage()) {
            return false;
        }
        AABB targetArea = attacker.getTargetVillageArea();
        if (targetArea == null) {
            return false;
        }
        this.targetMob = attacker.level().getNearestEntity(LivingEntity.class, entityPredicate, this.mob,
                this.mob.getX(), this.mob.getY() + this.mob.getEyeHeight(), this.mob.getZ(), targetArea);
        return targetMob != null;
    }

    @Override
    public void start() {
        attacker.setTarget(targetMob);
        super.start();
    }
}
