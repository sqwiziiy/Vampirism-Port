package de.teamlapen.vampirism.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/** The shared coffin anchor. Always relative to the HEAD block, not the synced sleep position. */
public record CoffinSleepPlacement(BlockPos head, Pose pose, double x, double y, double z, float bodyYaw) {
    @Nullable
    public static CoffinSleepPlacement atHead(BlockPos head, boolean vertical, Direction facing) {
        double x = head.getX();
        double y = head.getY();
        double z = head.getZ();
        if (!vertical) {
            return new CoffinSleepPlacement(head, Pose.SLEEPING, x + 0.5, y + 0.2, z + 0.5, 0);
        }
        // Exactly the server's existing placement and orientation for an upright coffin.
        return switch (facing) {
            case NORTH -> new CoffinSleepPlacement(head, Pose.STANDING, x + 0.5, y - 0.05, z + 0.3, 0);
            case EAST  -> new CoffinSleepPlacement(head, Pose.STANDING, x + 0.7, y - 0.05, z + 0.5, 90);
            case SOUTH -> new CoffinSleepPlacement(head, Pose.STANDING, x + 0.5, y - 0.05, z + 0.7, 180);
            case WEST  -> new CoffinSleepPlacement(head, Pose.STANDING, x + 0.3, y - 0.05, z + 0.5, 270);
            default -> null;
        };
    }

    /**
     * Resolve a server-confirmed sleep block to the head, requiring both loaded
     * halves of the same coffin variant. Unknown or invalid state is not corrected.
     */
    @Nullable
    public static CoffinSleepPlacement resolveOccupiedPair(BlockPos sleepingPos, Function<BlockPos, Half> getLoadedHalf) {
        Half sleeping = getLoadedHalf.apply(sleepingPos);
        if (sleeping == null || !sleeping.usable()) {
            return null;
        }
        BlockPos otherPos = sleeping.vertical()
                ? (sleeping.head() ? sleepingPos.below() : sleepingPos.above())
                : sleepingPos.relative(sleeping.head() ? sleeping.facing().getOpposite() : sleeping.facing());
        Half other = getLoadedHalf.apply(otherPos);
        if (other == null || !other.usable() || sleeping.coffinIdentity() != other.coffinIdentity()
                || sleeping.head() == other.head() || sleeping.vertical() != other.vertical()
                || sleeping.facing() != other.facing()) {
            return null;
        }
        return atHead(sleeping.head() ? sleepingPos : otherPos, sleeping.vertical(), sleeping.facing());
    }

    /** Snapshot of one loaded coffin block; identity is the actual registered block variant. */
    public record Half(Object coffinIdentity, boolean head, boolean vertical, Direction facing,
                       boolean occupied, boolean closed) {
        private boolean usable() {
            return coffinIdentity != null && facing != null && facing.getAxis().isHorizontal() && occupied && closed;
        }
    }

    public boolean vertical() {
        return pose == Pose.STANDING;
    }

    public AABB verticalBounds() {
        return new AABB(x - 0.2, head.getY() + 0.15, z - 0.2,
                x + 0.2, head.getY() + 1.3, z + 0.2);
    }

    public AABB horizontalBounds(EntityDimensions dimensions) {
        // Start from pose dimensions, never deflate the box left by the preceding tick.
        return dimensions.makeBoundingBox(x, y, z).deflate(0.3);
    }

    /** Reject a stale sleeping block after a teleport rather than dragging the client back. */
    public boolean withinLocalCorrectionRange(double currentX, double currentY, double currentZ) {
        double dx = currentX - x;
        double dy = currentY - y;
        double dz = currentZ - z;
        return dx * dx + dy * dy + dz * dz <= 16.0;
    }

    public boolean positionMatches(double currentX, double currentY, double currentZ) {
        return x == currentX && y == currentY && z == currentZ;
    }
}
