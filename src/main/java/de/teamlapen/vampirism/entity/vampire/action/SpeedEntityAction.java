package de.teamlapen.vampirism.entity.vampire.action;

import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.actions.ILastingAction;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Vampire entity action: temporarily boosts entity movement speed.
 * Fabric port of Forge SpeedEntityAction.
 *
 * <p>UUID matches Forge exactly to ensure consistent attribute modifier identity.
 */
public class SpeedEntityAction<T extends PathfinderMob & IEntityActionUser> extends VampireEntityAction<T> implements ILastingAction<T> {

    /** Matches Forge SpeedEntityAction.UUIDS exactly. */
    public static final UUID SPEED_MODIFIER_UUID = UUID.fromString("2b49cf70-b634-4e85-8c3e-0147919eaf54");

    public SpeedEntityAction(@NotNull EntityActionTier tier, EntityClassType... param) {
        super(tier, param);
    }

    @Override
    public void activate(T entity) {
    }

    @Override
    public void deactivate(@NotNull T entity) {
        var attr = entity.getRepresentingEntity().getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr != null) {
            attr.removeModifier(SPEED_MODIFIER_UUID);
        }
    }

    @Override
    public int getCooldown(int level) {
        return VampirismConfig.BALANCE.eaSpeedCooldown.get() * 20;
    }

    @Override
    public int getDuration(int level) {
        return VampirismConfig.BALANCE.eaSpeedDuration.get() * 20;
    }

    @Override
    public int getWeight(@NotNull PathfinderMob entity) {
        if (entity.getTarget() == null) return 0;
        double distanceToTarget = new Vec3(entity.getX(), entity.getY(), entity.getZ())
                .subtract(entity.getTarget().getX(), entity.getTarget().getY(), entity.getTarget().getZ())
                .length();
        if (distanceToTarget > 10) return 3;
        if (distanceToTarget > 5) return 2;
        return 1;
    }

    @Override
    public void onUpdate(@NotNull T entity, int duration) {
        var speedAttr = entity.getRepresentingEntity().getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null && speedAttr.getModifier(SPEED_MODIFIER_UUID) == null) {
            speedAttr.addPermanentModifier(new AttributeModifier(
                    SPEED_MODIFIER_UUID, "speedaction",
                    VampirismConfig.BALANCE.eaSpeedAmount.get(),
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        if (duration % 5 == 0 && entity.level() instanceof ServerLevel sl) {
            double maxDist = 0.5D;
            sl.sendParticles(ParticleTypes.CLOUD,
                    entity.getX() + (entity.getRandom().nextDouble() * maxDist) - maxDist / 2,
                    entity.getY() + 0.1,
                    entity.getZ() + (entity.getRandom().nextDouble() * maxDist) - maxDist / 2,
                    3, 0.3, 0.3, 0.3, 0.02);
        }
    }
}
