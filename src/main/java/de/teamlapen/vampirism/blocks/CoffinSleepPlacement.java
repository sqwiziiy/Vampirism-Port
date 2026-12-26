package de.teamlapen.vampirism.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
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

    /**
     * Resolve only an actual, nearby bed-sleeping player in a loaded, occupied and
     * closed coffin pair. DBNO is a pose without sleepingPos and must never match.
     * Common to the existing owner-client alignment and the ordinary travel guard.
     */
    @Nullable
    public static CoffinSleepPlacement occupiedFor(Player player) {
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || player.isPassenger()
                || !player.isSleeping()) return null;
        BlockPos sleepingPos = player.getSleepingPos().orElse(null);
        if (sleepingPos == null) return null;
        Level level = player.level();
        CoffinSleepPlacement placement = resolveOccupiedPair(sleepingPos, pos -> loadedHalf(level, pos));
        return placement != null && placement.withinLocalCorrectionRange(player.getX(), player.getY(), player.getZ())
                ? placement : null;
    }

    @Nullable
    private static Half loadedHalf(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CoffinBlock coffin)) return null;
        return new Half(coffin,
                state.getValue(CoffinBlock.PART) == CoffinBlock.CoffinPart.HEAD,
                state.getValue(CoffinBlock.VERTICAL), state.getValue(HORIZONTAL_FACING),
                state.getValue(BedBlock.OCCUPIED), state.getValue(CoffinBlock.CLOSED));
    }

    /**
     * Sleeping in a coffin is anchored, not a short fall that is repeated and
     * corrected each tick. Clear stale movement and fall accounting only while
     * the same strict occupied-coffin predicate holds; do not set a gravity flag
     * or teleport. The caller skips this one ordinary travel invocation.
     */
    public static boolean suspendOrdinaryTravel(Player player) {
        if (occupiedFor(player) == null) return false;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        return true;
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
