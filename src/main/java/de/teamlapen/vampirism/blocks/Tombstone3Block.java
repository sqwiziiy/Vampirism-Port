package de.teamlapen.vampirism.blocks;

import de.teamlapen.lib.lib.util.UtilLib;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public class Tombstone3Block extends VampirismHorizontalBlock {

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    /**
     * Older Fabric worlds contain single-block large tombstones. Do not remove
     * those blocks, or overwrite the position above them on chunk/neighbor loads.
     * Only a new normal item placement creates and marks a matched pair.
     */
    public static final BooleanProperty PAIRED = BooleanProperty.create("paired");
    private static final Map<Direction, VoxelShape> MAIN_SHAPES = rotate(VampirismVoxelShapes.TOMBSTONE3_MAIN);
    private static final Map<Direction, VoxelShape> SUB_SHAPES = rotate(VampirismVoxelShapes.TOMBSTONE3_SUB);

    public Tombstone3Block() {
        super(Properties.of().mapColor(MapColor.STONE).pushReaction(PushReaction.DESTROY)
                .strength(2.0F, 6.0F).noOcclusion(), VampirismVoxelShapes.TOMBSTONE3, true);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(PART, Part.MAIN).setValue(PAIRED, false));
    }

    private static Map<Direction, VoxelShape> rotate(VoxelShape north) {
        EnumMap<Direction, VoxelShape> result = new EnumMap<>(Direction.class);
        result.put(Direction.NORTH, north);
        result.put(Direction.EAST, UtilLib.rotateShape(north, UtilLib.RotationAmount.NINETY));
        result.put(Direction.SOUTH, UtilLib.rotateShape(north, UtilLib.RotationAmount.HUNDRED_EIGHTY));
        result.put(Direction.WEST, UtilLib.rotateShape(north, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY));
        return Map.copyOf(result);
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                         @NotNull BlockPos pos, @NotNull CollisionContext context) {
        // Keep the entire old visible model solid for legacy placements, without
        // requiring a new occupied block above an existing tombstone.
        if (!state.getValue(PAIRED)) {
            return super.getShape(state, level, pos, context);
        }
        return (state.getValue(PART) == Part.MAIN ? MAIN_SHAPES : SUB_SHAPES).get(state.getValue(FACING));
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return state.getValue(PAIRED) && state.getValue(PART) == Part.SUB
                ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        BlockPos upperPos = context.getClickedPos().above();
        if (context.getLevel().isOutsideBuildHeight(upperPos)
                || !context.getLevel().getBlockState(upperPos).canBeReplaced(context)) {
            return null;
        }
        // The initial position is unpaired until setPlacedBy can install both halves.
        return super.getStateForPlacement(context);
    }

    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                            @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || state.getValue(PART) != Part.MAIN || state.getValue(PAIRED)
                || level.getBlockState(pos) != state) {
            return;
        }
        BlockPos upperPos = pos.above();
        if (level.isOutsideBuildHeight(upperPos)) {
            return;
        }
        BlockState oldUpper = level.getBlockState(upperPos);
        if (!oldUpper.canBeReplaced()) {
            // A neighbor may have changed between the item preflight and placement.
            // Keep the placed base as legacy/unpaired rather than overwrite it.
            return;
        }
        BlockState main = state.setValue(PAIRED, true);
        BlockState upper = main.setValue(PART, Part.SUB);
        // Install the upper half without shape callbacks until the lower half is paired.
        // Otherwise its validation would delete the new upper half before the lower is marked.
        if (!level.setBlock(upperPos, upper, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) {
            return;
        }
        if (level.getBlockState(pos) == state && level.getBlockState(upperPos) == upper
                && level.setBlock(pos, main, Block.UPDATE_ALL)) {
            level.blockUpdated(upperPos, this);
            level.getBlockState(upperPos).updateNeighbourShapes(level, upperPos, Block.UPDATE_ALL);
        } else if (level.getBlockState(upperPos) == upper) {
            // Restore only the upper state this placement wrote; never remove a different block.
            level.setBlock(upperPos, oldUpper, Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    @Override
    public @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction,
                                         @NotNull BlockState neighbor, @NotNull LevelAccessor level,
                                         @NotNull BlockPos pos, @NotNull BlockPos neighborPos) {
        Direction partnerDirection = state.getValue(PART) == Part.MAIN ? Direction.UP : Direction.DOWN;
        if (state.getValue(PAIRED) && direction == partnerDirection && !isPartner(state, neighbor)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    private boolean isPartner(BlockState state, BlockState neighbor) {
        return neighbor.is(this) && neighbor.getValue(PAIRED)
                && neighbor.getValue(PART) != state.getValue(PART)
                && neighbor.getValue(FACING) == state.getValue(FACING);
    }

    @Override
    public void playerWillDestroy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PAIRED)
                && state.getValue(PART) == Part.SUB) {
            BlockPos mainPos = pos.below();
            BlockState main = level.getBlockState(mainPos);
            if (isPartner(state, main)) {
                // In creative both halves disappear without the main's survival loot.
                level.setBlock(mainPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, mainPos, Block.getId(main));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public boolean isPathfindable(@NotNull BlockState state, @NotNull BlockGetter level,
                                  @NotNull BlockPos pos, @NotNull PathComputationType type) {
        return false;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, PAIRED);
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
