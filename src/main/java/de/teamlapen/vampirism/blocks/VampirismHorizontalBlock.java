package de.teamlapen.vampirism.blocks;

import de.teamlapen.lib.lib.util.UtilLib;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public class VampirismHorizontalBlock extends VampirismBlock {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private final VoxelShape shape;
    private final Map<Direction, VoxelShape> rotatedShapes;

    public VampirismHorizontalBlock(@NotNull Properties properties) {
        this(properties, Shapes.block());
    }

    public VampirismHorizontalBlock(@NotNull Properties properties, @NotNull VoxelShape shape) {
        this(properties, shape, false);
    }

    public VampirismHorizontalBlock(@NotNull Properties properties, @NotNull VoxelShape shape, boolean rotateShape) {
        super(properties);
        this.shape = shape;
        if (rotateShape) {
            EnumMap<Direction, VoxelShape> byFacing = new EnumMap<>(Direction.class);
            byFacing.put(Direction.NORTH, shape);
            byFacing.put(Direction.EAST, UtilLib.rotateShape(shape, UtilLib.RotationAmount.NINETY));
            byFacing.put(Direction.SOUTH, UtilLib.rotateShape(shape, UtilLib.RotationAmount.HUNDRED_EIGHTY));
            byFacing.put(Direction.WEST, UtilLib.rotateShape(shape, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY));
            this.rotatedShapes = Map.copyOf(byFacing);
        } else {
            this.rotatedShapes = Map.of();
        }
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public @NotNull BlockState rotate(@NotNull BlockState state, @NotNull Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public @NotNull BlockState mirror(@NotNull BlockState state, @NotNull Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull net.minecraft.core.BlockPos pos, @NotNull CollisionContext context) {
        return rotatedShapes.getOrDefault(state.getValue(FACING), shape);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
}
