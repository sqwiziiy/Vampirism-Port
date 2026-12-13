package de.teamlapen.vampirism.entity.ai.goals;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.NotNull;

public class AttackMeleeNoSunGoal extends MeleeAttackGoal {

    public AttackMeleeNoSunGoal(@NotNull PathfinderMob creature, double speedIn, boolean useLongMemory) {
        super(creature, speedIn, useLongMemory);
    }

    @Override
    public boolean canUse() {
        boolean canUse = super.canUse();
        if (canUse) {
            LivingEntity target = this.mob.getTarget();
            if (target != null) {
                double distance = this.mob.distanceToSqr(target.getX(), target.getBoundingBox().minY, target.getZ());
                if (distance <= this.getAttackReachSqr(target)) {
                    return true;
                }
            }
            boolean avoidSun = false;
            if (this.mob.getNavigation() instanceof GroundPathNavigation navigation) {
                avoidSun = navigation.avoidSun;
            }
            if (avoidSun) {
                Path path = this.path;
                if (path == null) {
                    return false;
                }
                if (this.mob.getCommandSenderWorld().canSeeSkyFromBelowWater(new BlockPos(
                        Mth.floor(this.mob.getX()),
                        (int) (this.mob.getBoundingBox().minY + 0.5D),
                        Mth.floor(this.mob.getZ())))) {
                    return false;
                }
                for (int i = 0; i < path.getNodeCount(); ++i) {
                    Node node = path.getNode(i);
                    if (this.mob.getCommandSenderWorld().canSeeSkyFromBelowWater(new BlockPos(node.x, node.y, node.z))) {
                        path.truncateNodes(Math.max(i - 1, 0));
                        return path.getNodeCount() > 1;
                    }
                }
            }
        }
        return canUse;
    }
}
