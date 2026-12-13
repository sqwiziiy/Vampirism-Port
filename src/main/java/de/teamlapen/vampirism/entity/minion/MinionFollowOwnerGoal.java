package de.teamlapen.vampirism.entity.minion;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public final class MinionFollowOwnerGoal extends Goal {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    private final @NotNull PathfinderMob mob;
    private final @NotNull Supplier<Optional<LivingEntity>> ownerSupplier;
    private final @NotNull BooleanSupplier activeSupplier;
    private final double speedModifier;
    private final float startDistance;
    private final float stopDistance;
    @Nullable
    private LivingEntity owner;

    public MinionFollowOwnerGoal(@NotNull PathfinderMob mob,
                                 @NotNull Supplier<Optional<LivingEntity>> ownerSupplier,
                                 @NotNull BooleanSupplier activeSupplier,
                                 double speedModifier,
                                 float startDistance,
                                 float stopDistance) {
        this.mob = mob;
        this.ownerSupplier = ownerSupplier;
        this.activeSupplier = activeSupplier;
        this.speedModifier = speedModifier;
        this.startDistance = startDistance;
        this.stopDistance = stopDistance;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!this.activeSupplier.getAsBoolean()) {
            this.owner = this.ownerSupplier.get().orElse(null);
            if (MINION_DEBUG && this.owner != null) {
                LOGGER.info("[VAMPIRISM MINION DEBUG] minion_command_stay_follow_blocked minion={} distance={}",
                        this.mob.getUUID(), this.mob.distanceTo(this.owner));
            }
            return false;
        }
        this.owner = this.ownerSupplier.get().orElse(null);
        return this.owner != null && this.owner.isAlive() && this.mob.distanceToSqr(this.owner) > this.startDistance * this.startDistance;
    }

    @Override
    public boolean canContinueToUse() {
        return this.activeSupplier.getAsBoolean()
                && this.owner != null
                && this.owner.isAlive()
                && this.mob.distanceToSqr(this.owner) > this.stopDistance * this.stopDistance
                && !this.mob.getNavigation().isDone();
    }

    @Override
    public void start() {
        if (this.owner != null) {
            this.mob.getNavigation().moveTo(this.owner, this.speedModifier);
        }
    }

    @Override
    public void stop() {
        this.owner = null;
        this.mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (this.owner != null) {
            this.mob.getLookControl().setLookAt(this.owner, 10.0F, 10.0F);
            this.mob.getNavigation().moveTo(this.owner, this.speedModifier);
        }
    }
}
