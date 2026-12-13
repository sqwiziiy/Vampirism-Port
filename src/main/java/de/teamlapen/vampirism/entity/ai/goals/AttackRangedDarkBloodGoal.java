package de.teamlapen.vampirism.entity.ai.goals;

import de.teamlapen.vampirism.entity.DarkBloodProjectileEntity;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.EnumSet;

/**
 * Ranged dark-blood projectile attack used by Vampire Barons.
 */
public class AttackRangedDarkBloodGoal extends Goal {

    protected final VampireBaronEntity entity;
    private final int attackCooldown;
    private final int maxAttackDistance;
    private final float directDamage;
    private final float indirectDamage;
    private int attackTime;
    private int seeTime;

    public AttackRangedDarkBloodGoal(VampireBaronEntity entity, int cooldown, int maxDistance,
                                     float directDamage, float indirectDamage) {
        this.entity = entity;
        this.attackCooldown = cooldown;
        this.maxAttackDistance = maxDistance;
        this.directDamage = directDamage;
        this.indirectDamage = indirectDamage;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return entity.getTarget() != null;
    }

    @Override
    public void stop() {
        seeTime = 0;
        attackTime = 0;
    }

    @Override
    public void tick() {
        if (attackTime > 0) {
            attackTime--;
            return;
        }

        LivingEntity target = entity.getTarget();
        if (target == null) {
            return;
        }

        double distance = this.entity.distanceToSqr(target.getX(), target.getBoundingBox().minY, target.getZ());
        boolean canSee = this.entity.getSensing().hasLineOfSight(target);
        boolean couldSee = this.seeTime > 0;
        if (canSee != couldSee) {
            this.seeTime = 0;
        }
        if (canSee) {
            ++this.seeTime;
            this.entity.lookAt(target, 19.0F, 10.0F);
            this.entity.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition(1.0F));
        } else {
            --this.seeTime;
        }

        if (distance <= this.maxAttackDistance && this.seeTime >= 20) {
            attack(target);
            this.attackTime = attackCooldown;
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20));
        } else {
            this.entity.getNavigation().moveTo(target, 1.0);
        }
    }

    protected void attack(@NotNull LivingEntity target) {
        Vec3 direction = target.position()
                .add(0, target.getBbHeight() * 0.6F, 0)
                .subtract(entity.getEyePosition(1F))
                .normalize();

        DarkBloodProjectileEntity projectile = new DarkBloodProjectileEntity(entity.level(),
                entity.getX() + direction.x * 0.3F,
                entity.getY() + entity.getEyeHeight() * 0.9F,
                entity.getZ() + direction.z * 0.3F,
                direction.x, direction.y, direction.z);
        projectile.setOwner(entity);
        projectile.setDamage(directDamage, indirectDamage);
        projectile.setMotionFactor(entity.distanceToSqr(target) > 64 ? 0.95F : 0.75F);
        projectile.setInitialNoClip();
        projectile.excludeShooter();

        entity.level().addFreshEntity(projectile);
    }
}
