package de.teamlapen.vampirism.blocks;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableTable;
import com.google.common.collect.Table;
import com.mojang.datafixers.util.Pair;
import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Part of a 2x2 block tent.
 * Position property contains the position within the 4-block arrangement:
 * 23
 * 10
 */
public class TentBlock extends Block {

    private static final Logger LOGGER = LogManager.getLogger(TentBlock.class);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /**
     * Arrangement:
     * 23
     * 10
     */
    public static final IntegerProperty POSITION = IntegerProperty.create("position", 0, 3);

    private static final @NotNull Table<Direction, Integer, VoxelShape> shapes;

    // Phase 67C Hotfix2: Tent sleep position offsets — (x, z) offsets added to the block position to
    // align the sleeping player correctly inside the tent. Values ported from Forge TentBlock.offsets.
    private static final @NotNull Table<Direction, Integer, Pair<Double, Double>> offsets;
    // Phase 67C Hotfix2: Maps vanilla BedSleepingProblem reasons to Vampirism tent message translations.
    private static final @NotNull Map<Player.BedSleepingProblem, Component> sleepResults;

    static {
        VoxelShape NORTH = makeShape();
        VoxelShape EAST = UtilLib.rotateShape(NORTH, UtilLib.RotationAmount.NINETY);
        VoxelShape SOUTH = UtilLib.rotateShape(NORTH, UtilLib.RotationAmount.HUNDRED_EIGHTY);
        VoxelShape WEST = UtilLib.rotateShape(NORTH, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY);
        VoxelShape BACK = makeShapeBack1();
        VoxelShape BACKMIRROR = makeShapeBack2();
        VoxelShape SOUTHR = Shapes.or(SOUTH, BACK);
        VoxelShape NORTHL = Shapes.or(NORTH, BACKMIRROR);

        ImmutableTable.Builder<Direction, Integer, VoxelShape> b = ImmutableTable.builder();
        b.put(Direction.NORTH, 0, NORTH);
        b.put(Direction.NORTH, 1, NORTH);
        b.put(Direction.NORTH, 2, NORTHL);
        b.put(Direction.NORTH, 3, UtilLib.rotateShape(SOUTHR, UtilLib.RotationAmount.HUNDRED_EIGHTY));
        b.put(Direction.EAST, 0, EAST);
        b.put(Direction.EAST, 1, EAST);
        b.put(Direction.EAST, 2, UtilLib.rotateShape(NORTHL, UtilLib.RotationAmount.NINETY));
        b.put(Direction.EAST, 3, UtilLib.rotateShape(SOUTHR, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY));
        b.put(Direction.SOUTH, 0, SOUTH);
        b.put(Direction.SOUTH, 1, SOUTH);
        b.put(Direction.SOUTH, 2, UtilLib.rotateShape(NORTHL, UtilLib.RotationAmount.HUNDRED_EIGHTY));
        b.put(Direction.SOUTH, 3, SOUTHR);
        b.put(Direction.WEST, 0, WEST);
        b.put(Direction.WEST, 1, WEST);
        b.put(Direction.WEST, 2, UtilLib.rotateShape(NORTHL, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY));
        b.put(Direction.WEST, 3, UtilLib.rotateShape(SOUTHR, UtilLib.RotationAmount.NINETY));
        shapes = b.build();
    }

    static {
        ImmutableTable.Builder<Direction, Integer, Pair<Double, Double>> ob = ImmutableTable.builder();
        ob.put(Direction.NORTH, 0, Pair.of(1.0, 1.6));
        ob.put(Direction.NORTH, 1, Pair.of(1.0, -0.6));
        ob.put(Direction.NORTH, 2, Pair.of(1.0, 0.4));
        ob.put(Direction.NORTH, 3, Pair.of(1.0, 0.6));
        ob.put(Direction.EAST,  0, Pair.of(-0.6, 1.0));
        ob.put(Direction.EAST,  1, Pair.of(1.6, 1.0));
        ob.put(Direction.EAST,  2, Pair.of(0.6, 1.0));
        ob.put(Direction.EAST,  3, Pair.of(0.4, 1.0));
        ob.put(Direction.SOUTH, 0, Pair.of(0.0, -0.6));
        ob.put(Direction.SOUTH, 1, Pair.of(0.0, 1.6));
        ob.put(Direction.SOUTH, 2, Pair.of(0.0, 0.6));
        ob.put(Direction.SOUTH, 3, Pair.of(0.0, 0.4));
        ob.put(Direction.WEST,  0, Pair.of(1.6, 0.0));
        ob.put(Direction.WEST,  1, Pair.of(-0.6, 0.0));
        ob.put(Direction.WEST,  2, Pair.of(0.4, 0.0));
        ob.put(Direction.WEST,  3, Pair.of(0.6, 0.0));
        offsets = ob.build();

        sleepResults = ImmutableMap.of(
                Player.BedSleepingProblem.NOT_POSSIBLE_NOW, Component.translatable("text.vampirism.tent.no_sleep"),
                Player.BedSleepingProblem.TOO_FAR_AWAY, Component.translatable("text.vampirism.tent.too_far_away"),
                Player.BedSleepingProblem.OBSTRUCTED, Component.translatable("text.vampirism.tent.obstructed")
        );
    }

    private static @NotNull VoxelShape makeShape() {
        return Shapes.or(
                Block.box(0, 0, 0, 16, 1, 16),
                Block.box(0.5, 1, 0, 1.4, 1.45, 16),
                Block.box(0.9, 1.4, 0, 1.8, 1.85, 16),
                Block.box(1.3, 1.8, 0, 2.2, 2.25, 16),
                Block.box(1.7, 2.2, 0, 2.6, 2.65, 16),
                Block.box(2.1, 2.6, 0, 3.0, 3.05, 16),
                Block.box(2.5, 3.0, 0, 3.4, 3.45, 16),
                Block.box(2.9, 3.4, 0, 3.8, 3.85, 16),
                Block.box(3.3, 3.8, 0, 4.2, 4.25, 16),
                Block.box(3.7, 4.2, 0, 4.6, 4.65, 16),
                Block.box(4.1, 4.6, 0, 5.0, 5.05, 16),
                Block.box(4.5, 5.0, 0, 5.4, 5.45, 16),
                Block.box(4.9, 5.4, 0, 5.8, 5.85, 16),
                Block.box(5.3, 5.8, 0, 6.2, 6.25, 16),
                Block.box(5.7, 6.2, 0, 6.6, 6.65, 16),
                Block.box(6.1, 6.6, 0, 7.0, 7.05, 16),
                Block.box(6.5, 7.0, 0, 7.4, 7.45, 16),
                Block.box(6.9, 7.4, 0, 7.8, 7.85, 16),
                Block.box(7.3, 7.8, 0, 8.2, 8.25, 16),
                Block.box(7.7, 8.2, 0, 8.6, 8.65, 16),
                Block.box(8.1, 8.6, 0, 9.0, 9.05, 16),
                Block.box(8.5, 9.0, 0, 9.4, 9.45, 16),
                Block.box(8.9, 9.4, 0, 9.8, 9.85, 16),
                Block.box(9.3, 9.8, 0, 10.2, 10.25, 16),
                Block.box(9.7, 10.2, 0, 10.6, 10.65, 16),
                Block.box(10.1, 10.6, 0, 11.0, 11.05, 16),
                Block.box(10.5, 11.0, 0, 11.4, 11.45, 16),
                Block.box(10.9, 11.4, 0, 11.8, 11.85, 16),
                Block.box(11.3, 11.8, 0, 12.2, 12.25, 16),
                Block.box(11.7, 12.2, 0, 12.6, 12.65, 16),
                Block.box(12.1, 12.6, 0, 13.0, 13.05, 16),
                Block.box(12.5, 13.0, 0, 13.4, 13.45, 16),
                Block.box(12.9, 13.4, 0, 13.8, 13.85, 16),
                Block.box(13.3, 13.8, 0, 14.2, 14.25, 16),
                Block.box(13.7, 14.2, 0, 14.6, 14.65, 16),
                Block.box(14.1, 14.6, 0, 15.0, 15.05, 16),
                Block.box(14.5, 15.0, 0, 15.4, 15.45, 16),
                Block.box(14.9, 15.4, 0, 15.8, 15.85, 16),
                Block.box(15, 15, 0, 16, 16, 16)
        );
    }

    private static @NotNull VoxelShape makeShapeBack1() {
        return Shapes.or(
                Block.box(14, 1, 0, 15, 1.85, 1),
                Block.box(13, 1, 0, 14, 2.65, 1),
                Block.box(12, 1, 0, 13, 3.85, 1),
                Block.box(11, 1, 0, 12, 4.65, 1),
                Block.box(10, 1, 0, 11, 5.85, 1),
                Block.box(9, 1, 0, 10, 6.65, 1),
                Block.box(8, 1, 0, 9, 7.85, 1),
                Block.box(7, 1, 0, 8, 8.65, 1),
                Block.box(6, 1, 0, 7, 9.85, 1),
                Block.box(5, 1, 0, 6, 10.65, 1),
                Block.box(4, 1, 0, 5, 11.85, 1),
                Block.box(3, 1, 0, 4, 12.65, 1),
                Block.box(2, 1, 0, 3, 13.85, 1),
                Block.box(1, 1, 0, 2, 14.65, 1),
                Block.box(0, 1, 0, 1, 15.85, 1)
        );
    }

    private static @NotNull VoxelShape makeShapeBack2() {
        return Shapes.or(
                Block.box(15, 1, 0, 16, 15.85, 1),
                Block.box(14, 1, 0, 15, 14.65, 1),
                Block.box(13, 1, 0, 14, 13.85, 1),
                Block.box(12, 1, 0, 13, 12.65, 1),
                Block.box(11, 1, 0, 12, 11.85, 1),
                Block.box(10, 1, 0, 11, 10.65, 1),
                Block.box(9, 1, 0, 10, 9.85, 1),
                Block.box(8, 1, 0, 9, 8.65, 1),
                Block.box(7, 1, 0, 8, 7.85, 1),
                Block.box(6, 1, 0, 7, 6.65, 1),
                Block.box(5, 1, 0, 6, 5.85, 1),
                Block.box(4, 1, 0, 5, 4.65, 1),
                Block.box(3, 1, 0, 4, 3.85, 1),
                Block.box(2, 1, 0, 3, 2.65, 1),
                Block.box(1, 1, 0, 2, 1.85, 1)
        );
    }

    public TentBlock(@NotNull Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(POSITION, 0)
                .setValue(BlockStateProperties.OCCUPIED, false));
    }

    @Override
    public boolean canSurvive(@NotNull BlockState blockState, @NotNull LevelReader worldReader, @NotNull BlockPos blockPos) {
        return worldReader.getBlockState(blockPos).isAir();
    }

    @NotNull
    @Override
    public VoxelShape getShape(@NotNull BlockState blockState, @NotNull BlockGetter blockReader, @NotNull BlockPos blockPos, @NotNull CollisionContext context) {
        VoxelShape shape = shapes.get(blockState.getValue(FACING), blockState.getValue(POSITION));
        return shape != null ? shape : super.getShape(blockState, blockReader, blockPos, context);
    }

    @NotNull
    @Override
    public BlockState updateShape(@NotNull BlockState stateIn, Direction facing, BlockState facingState, LevelAccessor worldIn, BlockPos currentPos, BlockPos facingPos) {
        Direction thisFacing = stateIn.getValue(FACING);
        int thisPos = stateIn.getValue(POSITION);
        if (facing == thisFacing.getClockWise()
                || (thisPos == 0 || thisPos == 2) && facing == thisFacing.getOpposite()
                || (thisPos == 1 || thisPos == 3) && facing == thisFacing) {
            boolean debug = Boolean.getBoolean("vampirism.tentDebug");
            boolean isTent = facingState.getBlock() instanceof TentBlock;
            if (debug && !isTent) {
                LOGGER.info("TENT_DEBUG_UPDATESHAPE pos={} pos_prop={} facing={} neighbor_facing={} neighbor_block={} cascade=AIR",
                        currentPos, thisPos, thisFacing, facing, facingState.getBlock().getName().getString());
            }
            return isTent
                    ? stateIn.setValue(BlockStateProperties.OCCUPIED, facingState.getValue(BlockStateProperties.OCCUPIED))
                    : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(stateIn, facing, facingState, worldIn, currentPos, facingPos);
    }

    @Override
    public void playerWillDestroy(@NotNull Level worldIn, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull Player player) {
        boolean debug = Boolean.getBoolean("vampirism.tentDebug");
        // In creative mode, also destroy the main block to prevent it from dropping an item.
        // In survival, the cascade is handled automatically via updateShape.
        if (!worldIn.isClientSide && player.isCreative()) {
            Direction thisFacing = state.getValue(FACING);
            int thisPos = state.getValue(POSITION);
            if (debug) {
                LOGGER.info("TENT_DEBUG_PLAYERWILLDESTROY pos={} pos_prop={} facing={} creative=true mode=creative_cleanup",
                        pos, thisPos, thisFacing);
            }
            if (thisPos != 0) {
                BlockPos main = switch (thisPos) {
                    case 1 -> pos.relative(thisFacing.getClockWise());
                    case 2 -> pos.relative(thisFacing.getOpposite()).relative(thisFacing.getClockWise());
                    case 3 -> pos.relative(thisFacing);
                    default -> null;
                };
                if (main != null) {
                    BlockState mainState = worldIn.getBlockState(main);
                    if (mainState.getBlock() == ModBlocks.TENT_MAIN) {
                        if (debug) {
                            LOGGER.info("TENT_DEBUG_PLAYERWILLDESTROY setBlock pos={} main_pos={} flag=35 drop_suppress=true",
                                    pos, main);
                        }
                        worldIn.setBlock(main, Blocks.AIR.defaultBlockState(), 35);
                        worldIn.levelEvent(player, 2001, main, Block.getId(mainState));
                    }
                }
            }
        } else if (!worldIn.isClientSide && debug) {
            Direction thisFacing = state.getValue(FACING);
            int thisPos = state.getValue(POSITION);
            LOGGER.info("TENT_DEBUG_PLAYERWILLDESTROY pos={} pos_prop={} facing={} creative=false mode=survival_cascade",
                    pos, thisPos, thisFacing);
        }
        super.playerWillDestroy(worldIn, pos, state, player);
    }

    // Note: getCloneItemStack is a Forge hook not present in vanilla/Fabric Block.
    // Middle-click pick-block will return the default item for this block type.
    public ItemStack getCloneItemStack(@NotNull BlockState state, @NotNull HitResult target, @NotNull BlockGetter world, @NotNull BlockPos pos, @NotNull Player player) {
        return new ItemStack(ModItems.ITEM_TENT);
    }

    @Override
    public void fallOn(@NotNull Level worldIn, @NotNull BlockState state, @NotNull BlockPos pos, @NotNull Entity entityIn, float fallDistance) {
        super.fallOn(worldIn, state, pos, entityIn, fallDistance * 0.7F);
    }

    @Override
    public void updateEntityAfterFallOn(@NotNull BlockGetter worldIn, @NotNull Entity entityIn) {
        if (entityIn.isShiftKeyDown()) {
            super.updateEntityAfterFallOn(worldIn, entityIn);
        } else {
            Vec3 vec3 = entityIn.getDeltaMovement();
            if (vec3.y < 0.0D) {
                double d0 = entityIn instanceof LivingEntity ? 1.0D : 0.8D;
                entityIn.setDeltaMovement(vec3.x, -vec3.y * 0.33D * d0, vec3.z);
            }
        }
    }

    // Phase 67C Hotfix2: Port Forge TentBlock.use() — handles right-click sleeping interaction.
    // Vampirism Forge uses isBed/getBedDirection hooks; Fabric requires explicit use() + sleep events.
    @NotNull
    @Override
    public InteractionResult use(@NotNull BlockState blockState, @NotNull Level world, @NotNull final BlockPos pos,
                                 @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult result) {
        if (world.isClientSide()) return InteractionResult.SUCCESS;
        // Only hunters can use a tent.
        if (!Helper.isHunter(player)) {
            player.displayClientMessage(Component.translatable("text.vampirism.tent.cant_use"), true);
            return InteractionResult.SUCCESS;
        }
        // Explode in Nether/End (mirrors Forge BedBlock behaviour).
        if (!BedBlock.canSetSpawn(world)) {
            world.removeBlock(pos, false);
            BlockPos other = pos.relative(blockState.getValue(FACING).getOpposite());
            if (world.getBlockState(other).is(this)) world.removeBlock(other, false);
            Vec3 vec3 = pos.getCenter();
            world.explode(null, world.damageSources().badRespawnPointExplosion(vec3), null, vec3, 5.0F, true, Level.ExplosionInteraction.BLOCK);
            return InteractionResult.SUCCESS;
        }
        if (blockState.getValue(BlockStateProperties.OCCUPIED)) {
            player.displayClientMessage(Component.translatable("text.vampirism.tent.occupied"), true);
            return InteractionResult.SUCCESS;
        }
        // Navigate any part to the main block (position 0).
        BlockState targetState = blockState;
        BlockPos targetPos = pos;
        Direction thisFacing = blockState.getValue(FACING);
        int thisPos = blockState.getValue(POSITION);
        if (thisPos != 0) {
            BlockPos main = switch (thisPos) {
                case 1 -> pos.relative(thisFacing.getClockWise());
                case 2 -> pos.relative(thisFacing.getOpposite()).relative(thisFacing.getClockWise());
                case 3 -> pos.relative(thisFacing);
                default -> null;
            };
            if (main != null) {
                targetState = world.getBlockState(main);
                targetPos = main;
            }
        }
        final BlockState finalTargetState = targetState;
        final BlockPos finalTargetPos = targetPos;
        player.startSleepInBed(finalTargetPos).ifLeft(problem -> {
            if (problem != null) {
                player.displayClientMessage(sleepResults.getOrDefault(problem, problem.getMessage()), true);
            }
        }).ifRight(u -> setTentSleepPosition(player, finalTargetPos,
                finalTargetState.getValue(POSITION), finalTargetState.getValue(FACING)));
        return InteractionResult.SUCCESS;
    }

    // Phase 67C Hotfix2: Adjusts sleeping player's position inside the tent to match original Forge alignment.
    private static void setTentSleepPosition(Player player, BlockPos pos, int position, Direction facing) {
        Pair<Double, Double> offset = offsets.get(facing, position);
        if (offset != null) {
            player.setPos(pos.getX() + offset.getFirst(), pos.getY() + 0.0625, pos.getZ() + offset.getSecond());
        }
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
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        builder.add(FACING, POSITION, BlockStateProperties.OCCUPIED);
    }
}
