package de.teamlapen.vampirism.blocks;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.sit.SitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.stats.Stats;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.stream.Stream;

public class ThroneBlock extends VampirismBlock {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final VoxelShape MAIN_NORTH = Stream.of(
            Block.box(2.0D, 0.0D, 2.2D, 13.5D, 10.4D, 14.0D),
            Block.box(2.0D, 9.0D, 1.2D, 13.5D, 16.0D, 3.0D),
            Block.box(0.5D, 13.5D, 2.2D, 2.7D, 15.5D, 14.2D),
            Block.box(13.3D, 13.5D, 2.2D, 15.5D, 15.5D, 14.2D))
            .reduce((left, right) -> Shapes.join(left, right, net.minecraft.world.phys.shapes.BooleanOp.OR))
            .orElse(Shapes.empty());
    private static final VoxelShape SUB_NORTH = Block.box(2.0D, 0.0D, 1.2D, 13.5D, 10.0D, 3.0D);
    private static final double DEFAULT_BLOCK_REACH = 4.5D;

    public ThroneBlock() {
        super(Properties.of().mapColor(MapColor.WOOD).ignitedByLava().pushReaction(PushReaction.DESTROY)
                .strength(2.0F, 3.0F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.MAIN));
        markDecorativeBlock();
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        BlockPos upperPos = context.getClickedPos().above();
        if (!context.getLevel().getBlockState(upperPos).canBeReplaced(context)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                            @Nullable net.minecraft.world.entity.LivingEntity placer, @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            BlockPos upperPos = pos.above();
            BlockState upperState = state.setValue(PART, Part.SUB);
            level.setBlock(upperPos, upperState, 3);
            level.blockUpdated(pos, Blocks.AIR);
            state.updateNeighbourShapes(level, pos, 3);
        }
    }

    @Override
    public BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction,
                                  @NotNull BlockState neighborState, @NotNull LevelAccessor level,
                                  @NotNull BlockPos pos, @NotNull BlockPos neighborPos) {
        Direction otherPartDirection = state.getValue(PART) == Part.MAIN ? Direction.UP : Direction.DOWN;
        if (direction == otherPartDirection) {
            return neighborState.is(this) && neighborState.getValue(PART) != state.getValue(PART)
                    ? state : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public void playerWillDestroy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == Part.SUB) {
            BlockPos lowerPos = pos.below();
            BlockState lowerState = level.getBlockState(lowerPos);
            if (lowerState.is(this) && lowerState.getValue(PART) == Part.MAIN) {
                level.setBlock(lowerPos, Blocks.AIR.defaultBlockState(), 35);
                level.levelEvent(player, 2001, lowerPos, Block.getId(lowerState));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                         @NotNull BlockState newState, boolean moving) {
        super.onRemove(state, level, pos, newState, moving);
        if (state.getBlock() != newState.getBlock()) {
            BlockPos mainPos = state.getValue(PART) == Part.MAIN ? pos : pos.below();
            for (SitEntity seat : SitEntity.at(level, mainPos)) {
                seat.discard();
            }
        }
    }

    @Override
    public RenderShape getRenderShape(@NotNull BlockState state) {
        return state.getValue(PART) == Part.MAIN ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    public boolean isPathfindable(@NotNull BlockState state, @NotNull BlockGetter level,
                                  @NotNull BlockPos pos, @NotNull PathComputationType type) {
        return false;
    }

    @Override
    public @NotNull BlockState mirror(@NotNull BlockState state, @NotNull Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @NotNull BlockState rotate(@NotNull BlockState state, @NotNull Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos, @NotNull CollisionContext context) {
        VoxelShape base = state.getValue(PART) == Part.MAIN ? MAIN_NORTH : SUB_NORTH;
        return switch (state.getValue(FACING)) {
            case EAST -> UtilLib.rotateShape(base, UtilLib.RotationAmount.NINETY);
            case SOUTH -> UtilLib.rotateShape(base, UtilLib.RotationAmount.HUNDRED_EIGHTY);
            case WEST -> UtilLib.rotateShape(base, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY);
            default -> base;
        };
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level,
                                          @NotNull BlockPos pos, @NotNull Player player,
                                          @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (!level.isClientSide) {
            player.awardStat(Stats.CUSTOM.get(ModStats.interact_with_throne));
        }
        Direction oppositeFacing = state.getValue(FACING).getOpposite();
        BlockPos seatPos = null;
        if (state.getValue(PART) == Part.MAIN
                && (hit.getDirection() == Direction.UP || hit.getDirection() == oppositeFacing)) {
            seatPos = pos;
        } else if (state.getValue(PART) == Part.SUB && hit.getDirection() == oppositeFacing
                && level.getBlockState(pos.below()).is(this)) {
            seatPos = pos.below();
        }
        if (seatPos == null) {
            return super.use(state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide) {
            startSitting(level, seatPos, player);
        }
        return InteractionResult.SUCCESS;
    }

    private static void startSitting(Level level, BlockPos seatPos, Player player) {
        if (player.isShiftKeyDown() || player.getVehicle() instanceof SitEntity
                || !player.getMainHandItem().isEmpty() || !isPlayerInRange(player, seatPos)
                || !SitEntity.at(level, seatPos).isEmpty()) {
            return;
        }
        SitEntity seat = SitEntity.create(level, seatPos, player.position());
        if (!level.addFreshEntity(seat)) {
            seat.discard();
            return;
        }
        if (!player.startRiding(seat)) {
            seat.discard();
        }
    }

    private static boolean isPlayerInRange(Player player, BlockPos pos) {
        Vec3 blockCenter = new Vec3(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        Vec3 playerCenter = player.position().add(0.5D, 0.5D, 0.5D);
        return Math.abs(blockCenter.x - playerCenter.x) <= DEFAULT_BLOCK_REACH
                && Math.abs(blockCenter.y - playerCenter.y) <= DEFAULT_BLOCK_REACH
                && Math.abs(blockCenter.z - playerCenter.z) <= DEFAULT_BLOCK_REACH;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    public enum Part implements StringRepresentable {
        MAIN("main"),
        SUB("sub");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public @NotNull String getSerializedName() {
            return name;
        }
    }
}
