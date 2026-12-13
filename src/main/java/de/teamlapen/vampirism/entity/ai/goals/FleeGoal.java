package de.teamlapen.vampirism.entity.ai.goals;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Basic Forge-compatible flee goal used by vampire sun avoidance.
 */
public abstract class FleeGoal extends Goal {

    private final @NotNull PathfinderMob creature;
    private final double movementSpeed;
    private final @NotNull Level world;
    private final boolean restrictToHome;
    private double shelterX;
    private double shelterY;
    private double shelterZ;

    public FleeGoal(@NotNull PathfinderMob creature, double movementSpeed, boolean restrictToHome) {
        this.creature = creature;
        this.movementSpeed = movementSpeed;
        this.restrictToHome = restrictToHome;
        this.world = creature.getCommandSenderWorld();
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!shouldFlee()) {
            return false;
        }
        Vec3 shelter = this.findPossibleShelter();
        if (shelter == null) {
            return false;
        }
        this.shelterX = shelter.x;
        this.shelterY = shelter.y;
        this.shelterZ = shelter.z;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return !this.creature.getNavigation().isDone();
    }

    @Override
    public void start() {
        this.creature.getNavigation().moveTo(this.shelterX, this.shelterY, this.shelterZ, this.movementSpeed);
    }

    protected abstract boolean isPositionAcceptable(@NotNull Level world, @NotNull BlockPos pos);

    protected abstract boolean shouldFlee();

    private @Nullable Vec3 findPossibleShelter() {
        RandomSource random = this.creature.getRandom();
        BlockPos currentPos = new BlockPos((int) this.creature.getX(), (int) this.creature.getBoundingBox().minY, (int) this.creature.getZ());

        for (int i = 0; i < 10; ++i) {
            BlockPos shelterPos = currentPos.offset(random.nextInt(20) - 10, random.nextInt(6) - 3, random.nextInt(20) - 10);
            if (!isPositionAcceptable(world, shelterPos)) {
                continue;
            }
            if (restrictToHome && !creature.getRestrictCenter().equals(BlockPos.ZERO) && !creature.isWithinRestriction(shelterPos)) {
                continue;
            }
            return new Vec3(shelterPos.getX(), shelterPos.getY(), shelterPos.getZ());
        }
        return null;
    }
}
