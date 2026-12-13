package de.teamlapen.vampirism.entity.vampire.action;

import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.actions.IInstantAction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.DarkBloodProjectileEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Real server-side port of Forge DarkProjectileEntityAction.
 * Fires a DarkBloodProjectileEntity at the current target.
 */
public class DarkProjectileEntityAction<T extends PathfinderMob & IEntityActionUser> extends VampireEntityAction<T> implements IInstantAction<T> {

    public DarkProjectileEntityAction(@NotNull EntityActionTier tier, EntityClassType... param) {
        super(tier, param);
    }

    @Override
    public boolean activate(@NotNull T entity) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }

        LivingEntity shooter = entity.getRepresentingEntity();
        if (entity.getTarget() == null) {
            return false;
        }

        Vec3 direction = new Vec3(
                entity.getTarget().getX() - entity.getX(),
                entity.getTarget().getY() - entity.getY(),
                entity.getTarget().getZ() - entity.getZ());
        if (direction.lengthSqr() < 1.0E-6D) {
            return false;
        }
        direction = direction.normalize();

        DarkBloodProjectileEntity projectile = new DarkBloodProjectileEntity(serverLevel,
                shooter.getX() + direction.x * 1.0F,
                shooter.getY() + shooter.getEyeHeight() * 0.9F,
                shooter.getZ() + direction.z * 1.0F,
                direction.x, direction.y, direction.z);
        projectile.setOwner(shooter);
        projectile.setDamage(VampirismConfig.BALANCE.eaDarkProjectileDamage.get().floatValue(),
                VampirismConfig.BALANCE.eaDarkProjectileIndirectDamage.get().floatValue());

        serverLevel.addFreshEntity(projectile);
        return true;
    }

    @Override
    public int getCooldown(int level) {
        return VampirismConfig.BALANCE.eaDarkProjectileCooldown.get() * 20;
    }

    @Override
    public int getWeight(@NotNull PathfinderMob entity) {
        if (entity.getTarget() == null) {
            return 0;
        }
        double distanceToTarget = new Vec3(entity.getX(), entity.getY(), entity.getZ())
                .subtract(entity.getTarget().getX(), entity.getTarget().getY(), entity.getTarget().getZ())
                .length();
        if (distanceToTarget > 20) {
            return 3;
        }
        if (distanceToTarget > 12) {
            return 2;
        }
        return 1;
    }
}