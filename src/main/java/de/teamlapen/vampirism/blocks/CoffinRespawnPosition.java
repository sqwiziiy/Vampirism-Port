package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

import java.util.Optional;

/** Resolves the existing coffin and bounded tent exit rules from saved spawn blocks. */
public final class CoffinRespawnPosition {

    private CoffinRespawnPosition() {
    }

    /** Mirrors {@link CoffinBlock#getRespawnPosition} without needing a LevelReader. */
    public static Optional<Vec3> fromBlockState(BlockState state, BlockPos pos) {
        if (!(state.getBlock() instanceof CoffinBlock)) {
            return Optional.empty();
        }
        return resolve(state, pos, false);
    }

    /** Returns a custom coffin position only for non-forced spawn points. */
    public static Optional<Vec3> forPlayerRespawn(BlockState state, BlockPos savedPos, boolean forced) {
        return resolve(state, savedPos, forced);
    }

    /**
     * Resolves this port's custom spawn blocks at the vanilla respawn entry point.
     * Coffin behavior remains delegated to the original policy. Tents intentionally
     * use a safe exit because the pinned Forge TentBlock has no respawn-position hook.
     */
    public static Optional<Vec3> forPlayerRespawn(ServerLevel level, BlockPos savedPos, boolean forced) {
        if (forced) {
            return Optional.empty();
        }
        BlockState savedState = level.getBlockState(savedPos);
        Optional<Vec3> coffinPosition = forPlayerRespawn(savedState, savedPos, false);
        if (coffinPosition.isPresent()) {
            return coffinPosition;
        }
        return forTentRespawn(level, savedState, savedPos);
    }

    private static Optional<Vec3> forTentRespawn(ServerLevel level, BlockState mainState, BlockPos mainPos) {
        if (mainState.getBlock() != ModBlocks.TENT_MAIN
                || mainState.getValue(TentBlock.POSITION) != 0) {
            return Optional.empty();
        }

        Direction backFacing = mainState.getValue(TentBlock.FACING);
        Direction bedFacing = backFacing.getOpposite();
        BlockPos sidePart = mainPos.relative(bedFacing.getCounterClockWise());
        BlockPos diagonalPart = mainPos.relative(bedFacing).relative(bedFacing.getCounterClockWise());
        BlockPos frontPart = mainPos.relative(bedFacing);
        if (!matchesTentPart(level, sidePart, 1, bedFacing)
                || !matchesTentPart(level, diagonalPart, 2, bedFacing)
                || !matchesTentPart(level, frontPart, 3, backFacing)) {
            return Optional.empty();
        }

        // The Forge tent occupies a 2x2 footprint; the main block's facing points
        // away from that footprint and gives one deterministic outside exit.
        BlockPos exitPos = mainPos.relative(backFacing);
        BlockPos supportPos = exitPos.below();
        BlockPos headPos = exitPos.above();
        if (!level.hasChunkAt(sidePart) || !level.hasChunkAt(diagonalPart) || !level.hasChunkAt(frontPart)
                || !level.hasChunkAt(exitPos) || !level.hasChunkAt(supportPos) || !level.hasChunkAt(headPos)
                || level.getBlockState(exitPos).getBlock() instanceof TentBlock
                || !level.getBlockState(supportPos).isFaceSturdy(level, supportPos, Direction.UP)
                || !level.getFluidState(exitPos).isEmpty() || !level.getFluidState(headPos).isEmpty()) {
            return Optional.empty();
        }

        AABB playerBox = new AABB(exitPos.getX() + 0.2D, exitPos.getY(), exitPos.getZ() + 0.2D,
                exitPos.getX() + 0.8D, exitPos.getY() + 1.8D, exitPos.getZ() + 0.8D);
        if (!level.noCollision(playerBox)) {
            return Optional.empty();
        }
        return Optional.of(new Vec3(exitPos.getX() + 0.5D, exitPos.getY(), exitPos.getZ() + 0.5D));
    }

    private static boolean matchesTentPart(ServerLevel level, BlockPos pos, int part, Direction facing) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof TentBlock
                && state.getBlock() != ModBlocks.TENT_MAIN
                && state.getValue(TentBlock.POSITION) == part
                && state.getValue(TentBlock.FACING) == facing;
    }

    private static Optional<Vec3> resolve(BlockState state, BlockPos pos, boolean forced) {
        if (!(state.getBlock() instanceof CoffinBlock)) {
            return Optional.empty();
        }
        CoffinRespawnPositionPolicy.Facing facing = switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case NORTH -> CoffinRespawnPositionPolicy.Facing.NORTH;
            case EAST -> CoffinRespawnPositionPolicy.Facing.EAST;
            case SOUTH -> CoffinRespawnPositionPolicy.Facing.SOUTH;
            case WEST -> CoffinRespawnPositionPolicy.Facing.WEST;
            default -> throw new IllegalStateException("Coffin facing must be horizontal");
        };
        Optional<CoffinRespawnPositionPolicy.Position> result = CoffinRespawnPositionPolicy.resolve(
                true,
                forced,
                state.getValue(CoffinBlock.VERTICAL),
                state.getValue(CoffinBlock.PART) == CoffinBlock.CoffinPart.HEAD,
                pos.getX(), pos.getY(), pos.getZ(), facing);
        return result.map(position -> new Vec3(position.x(), position.y(), position.z()));
    }
}
