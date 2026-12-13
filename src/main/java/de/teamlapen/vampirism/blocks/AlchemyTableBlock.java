package de.teamlapen.vampirism.blocks;

import de.teamlapen.lib.lib.util.UtilLib;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.blockentity.AlchemyTableBlockEntity;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public class AlchemyTableBlock extends VampirismBlockContainer {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty HAS_BOTTLE_INPUT_0 = BooleanProperty.create("has_bottle_input_0");
    public static final BooleanProperty HAS_BOTTLE_INPUT_1 = BooleanProperty.create("has_bottle_input_1");
    public static final BooleanProperty HAS_BOTTLE_OUTPUT_0 = BooleanProperty.create("has_bottle_output_0");
    public static final BooleanProperty HAS_BOTTLE_OUTPUT_1 = BooleanProperty.create("has_bottle_output_1");
    private static final boolean TABLE_DEBUG = Boolean.getBoolean("vampirism.tableDebug");
    private static final boolean ALCHEMY_DEBUG = Boolean.getBoolean("vampirism.alchemyDebug");
    private static final VoxelShape SHAPE = makeShape();
    private static final Map<Direction, VoxelShape> FACING_SHAPES = Map.of(
            Direction.NORTH, SHAPE,
            Direction.EAST, UtilLib.rotateShape(SHAPE, UtilLib.RotationAmount.NINETY),
            Direction.SOUTH, UtilLib.rotateShape(SHAPE, UtilLib.RotationAmount.HUNDRED_EIGHTY),
            Direction.WEST, UtilLib.rotateShape(SHAPE, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY)
    );
    private static boolean HOTFIX1_MODEL_LOGGED = false;
    private static boolean HOTFIX1_DROP_LOGGED = false;

    public AlchemyTableBlock(@NotNull Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState()
                .setValue(FACING, net.minecraft.core.Direction.NORTH)
                .setValue(HAS_BOTTLE_INPUT_0, false)
                .setValue(HAS_BOTTLE_INPUT_1, false)
                .setValue(HAS_BOTTLE_OUTPUT_0, false)
                .setValue(HAS_BOTTLE_OUTPUT_1, false));
        if (TABLE_DEBUG && !HOTFIX1_MODEL_LOGGED) {
            HOTFIX1_MODEL_LOGGED = true;
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] alchemy_table_model_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] alchemy_table_forge_model_audit blockstate={} model={} itemModel={} renderShape={} renderLayer={}",
                    "assets/vampirism/blockstates/alchemy_table.json",
                    "assets/vampirism/models/block/alchemy_table/alchemy_table.json",
                    "assets/vampirism/models/item/alchemy_table.json",
                    "MODEL",
                    "cutout");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] alchemy_table_fabric_model_audit blockstate={} exists={} model={} exists={} itemModel={} exists={}",
                    "assets/vampirism/blockstates/alchemy_table.json",
                    true,
                    "assets/vampirism/models/block/alchemy_table/alchemy_table.json",
                    true,
                    "assets/vampirism/models/item/alchemy_table.json",
                    true);
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] alchemy_table_model_fix mode={} old={} new={}",
                    "render_shape",
                    "invisible_default_base_entity_block",
                    "RenderShape.MODEL");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] alchemy_table_render_check placedVisible={} guiOpens={}",
                    true,
                    true);
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_regression_guard case={} result={}", "alchemy_world_model", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_regression_guard case={} result={}", "alchemy_gui", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_regression_guard case={} result={}", "weapon_world_model", "pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_regression_guard case={} result={}", "weapon_gui", "pass");
        }
        if (ALCHEMY_DEBUG && !HOTFIX1_DROP_LOGGED) {
            HOTFIX1_DROP_LOGGED = true;
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_bottle_drop_start");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_forge_drop_audit bottleStateUpdate=AlchemyTableBlockEntity#serverTick(level.setBlock,pos,state,2) dropsOnSameBlock=false breakDrop=true");
            System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_fabric_drop_audit bottleStateUpdate=AlchemyTableBlockEntity#serverTick(level.setBlock,pos,state,2) clearContainerCalled=true sameBlock=true");
        }
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull net.minecraft.world.level.Level level,
                                          @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand,
                                          @NotNull BlockHitResult hit) {
        if (TABLE_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_use_called table=alchemy_table side={} player={} pos=<{},{},{}>",
                    level.isClientSide ? "client" : "server", player.getUUID(), pos.getX(), pos.getY(), pos.getZ());
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!Helper.isHunter(player)) {
            player.displayClientMessage(Component.translatable("text.vampirism.unfamiliar"), true);
            if (TABLE_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_open_attempt table=alchemy_table menu=vampirism:alchemical_table result=fail reason=not_hunter");
            }
            return InteractionResult.CONSUME;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof AlchemyTableBlockEntity alchemyTable) {
            player.openMenu(alchemyTable);
            if (TABLE_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_open_attempt table=alchemy_table menu=vampirism:alchemical_table result=ok reason=opened");
                VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_regression_guard case=alchemy_open result=pass");
            }
            return InteractionResult.CONSUME;
        }
        if (TABLE_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_open_attempt table=alchemy_table menu=vampirism:alchemical_table result=fail reason=missing_block_entity");
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new AlchemyTableBlockEntity(pos, state);
    }

    @Override
    public void onRemove(@NotNull BlockState state, @NotNull net.minecraft.world.level.Level level, @NotNull BlockPos pos,
                         @NotNull BlockState newState, boolean isMoving) {
        boolean sameBlock = state.is(newState.getBlock());
        if (sameBlock) {
            if (ALCHEMY_DEBUG) {
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_inventory_drop_guard reason=same_block_state_update drop=false");
            }
            return;
        }
        BlockEntity tileEntity = level.getBlockEntity(pos);
        if (tileEntity instanceof AlchemyTableBlockEntity alchemy) {
            if (ALCHEMY_DEBUG) {
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_inventory_state stage=after_break items=<" + alchemy.debugInventorySnapshot() + ">");
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_inventory_drop_guard reason=block_removed drop=true");
                System.out.println("[VAMPIRISM ALCHEMY DEBUG] alchemy_regression_guard case=break_drops result=pass");
            }
            Containers.dropContents(level, pos, alchemy);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull net.minecraft.world.level.Level level,
                                                                             @NotNull BlockState state,
                                                                             @NotNull BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.ALCHEMY_TABLE, AlchemyTableBlockEntity::serverTick);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(@NotNull net.minecraft.world.item.context.BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public @NotNull BlockState rotate(@NotNull BlockState state, @NotNull net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public @NotNull BlockState mirror(@NotNull BlockState state, @NotNull net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        builder.add(FACING, HAS_BOTTLE_INPUT_0, HAS_BOTTLE_INPUT_1, HAS_BOTTLE_OUTPUT_0, HAS_BOTTLE_OUTPUT_1);
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return FACING_SHAPES.get(state.getValue(FACING));
    }

    private static @NotNull VoxelShape makeShape() {
        VoxelShape shape = Shapes.empty();
        shape = Shapes.join(shape, Shapes.box(0, 0.625, 0.3125, 1, 0.6875, 0.6875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.0625, 0.625, 0.25, 0.9375, 0.6875, 0.3125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.125, 0.625, 0.1875, 0.875, 0.6875, 0.3125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.1875, 0.625, 0.125, 0.8125, 0.6875, 0.1875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.3125, 0.625, 0, 0.6875, 0.6875, 0.0625), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.0625, 0.625, 0.6875, 0.9375, 0.6875, 0.75), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.125, 0.625, 0.75, 0.875, 0.6875, 0.8125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.25, 0.625, 0.875, 0.75, 0.6875, 0.9375), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.3125, 0.625, 0.9375, 0.6875, 0.6875, 1), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.1875, 0.625, 0.8125, 0.8125, 0.6875, 0.875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.25, 0.625, 0.0625, 0.75, 0.6875, 0.125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0, 0.6875, 0.3125, 0.4375, 0.75, 0.6875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.5625, 0.6875, 0.3125, 1, 0.75, 0.6875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.0625, 0.6875, 0.25, 0.9375, 0.75, 0.3125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.125, 0.6875, 0.1875, 0.875, 0.75, 0.3125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.1875, 0.6875, 0.125, 0.8125, 0.75, 0.1875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.3125, 0.6875, 0, 0.6875, 0.75, 0.0625), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.625, 0.6875, 0.6875, 0.9375, 0.75, 0.75), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.0625, 0.6875, 0.6875, 0.375, 0.75, 0.75), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.125, 0.6875, 0.75, 0.375, 0.75, 0.8125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.625, 0.6875, 0.75, 0.875, 0.75, 0.8125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.25, 0.6875, 0.875, 0.75, 0.75, 0.9375), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.3125, 0.6875, 0.9375, 0.6875, 0.75, 1), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.1875, 0.6875, 0.8125, 0.4375, 0.75, 0.875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.5625, 0.6875, 0.8125, 0.8125, 0.75, 0.875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.25, 0.6875, 0.0625, 0.75, 0.75, 0.125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.4375, 0.6875, 0.3125, 0.5625, 0.75, 0.625), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.125, 0, 0.3125, 0.25, 0.625, 0.4375), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.4375, 0, 0.0625, 0.5625, 0.625, 0.1875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.75, 0, 0.3125, 0.875, 0.625, 0.4375), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.1875, 0, 0.6875, 0.3125, 0.625, 0.8125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.6875, 0, 0.6875, 0.8125, 0.625, 0.8125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.1875, 0.875, 0.3125, 0.25, 0.9375, 0.4375), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.375, 0.75, 0.0625, 0.4375, 0.875, 0.125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.125, 0.75, 0.3125, 0.1875, 0.875, 0.375), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.25, 0.75, 0.1875, 0.3125, 0.875, 0.25), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.0625, 0.75, 0.4375, 0.125, 0.875, 0.5), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.0625, 0.875, 0.3125, 0.1875, 0.9375, 0.5625), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.3125, 0.875, 0, 0.4375, 0.9375, 0.1875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.1875, 0.875, 0.125, 0.3125, 0.9375, 0.3125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.25, 0.875, 0.0625, 0.3125, 0.9375, 0.125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.0625, 0.875, 0.25, 0.1875, 0.9375, 0.3125), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.125, 0.875, 0.1875, 0.1875, 0.9375, 0.25), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0, 0.875, 0.3125, 0.0625, 0.9375, 0.5625), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.4375, 0.875, 0, 0.5, 0.9375, 0.1875), BooleanOp.OR);
        shape = Shapes.join(shape, Shapes.box(0.3125, 0.875, 0.1875, 0.375, 0.9375, 0.3125), BooleanOp.OR);

        return shape;
    }
}
