package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.inventory.HunterTableMenu;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public class HunterTableBlock extends VampirismHorizontalBlock {

    public static final EnumProperty<TableVariant> VARIANT = EnumProperty.create("variant", TableVariant.class);
    private static final Map<TableVariant, Map<Direction, VoxelShape>> SHAPES = createShapes();

    public HunterTableBlock(@NotNull Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(VARIANT, TableVariant.SIMPLE));
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                       @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPES.get(state.getValue(VARIANT)).get(state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        return this.defaultBlockState()
                .setValue(FACING, facing)
                .setValue(VARIANT, determineTier(context.getLevel(), context.getClickedPos(), facing));
    }

    @Override
    public void neighborChanged(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                @NotNull Block block, @NotNull BlockPos fromPos, boolean isMoving) {
        if (fromPos.getY() != pos.getY()) {
            return;
        }
        TableVariant newVariant = determineTier(level, pos, state.getValue(FACING));
        if (newVariant != state.getValue(VARIANT)) {
            level.setBlock(pos, state.setValue(VARIANT, newVariant), 2);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(VARIANT);
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                          @NotNull Player player, @NotNull InteractionHand hand,
                                          @NotNull BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            if (Helper.isHunter(serverPlayer)) {
                serverPlayer.awardStat(ModStats.interact_with_research_table);
                serverPlayer.openMenu(new SimpleMenuProvider(
                        (id, inventory, menuPlayer) -> new HunterTableMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                        Component.translatable("container.crafting")));
            } else {
                player.displayClientMessage(Component.translatable("text.vampirism.unfamiliar"), true);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static @NotNull TableVariant determineTier(@NotNull LevelReader level, @NotNull BlockPos pos, @NotNull Direction facing) {
        Block behind = level.getBlockState(pos.relative(facing)).getBlock();
        Block left = level.getBlockState(pos.relative(facing.getClockWise())).getBlock();
        Block right = level.getBlockState(pos.relative(facing.getCounterClockWise())).getBlock();
        Block front = level.getBlockState(pos.relative(facing.getOpposite())).getBlock();
        boolean weaponTable = behind == ModBlocks.WEAPON_TABLE || left == ModBlocks.WEAPON_TABLE || right == ModBlocks.WEAPON_TABLE || front == ModBlocks.WEAPON_TABLE;
        boolean potionTable = behind == ModBlocks.POTION_TABLE || left == ModBlocks.POTION_TABLE || right == ModBlocks.POTION_TABLE || front == ModBlocks.POTION_TABLE;
        boolean cauldron = behind == ModBlocks.ALCHEMICAL_CAULDRON || left == ModBlocks.ALCHEMICAL_CAULDRON || right == ModBlocks.ALCHEMICAL_CAULDRON || front == ModBlocks.ALCHEMICAL_CAULDRON;
        return getTierFor(weaponTable, potionTable, cauldron);
    }

    public static @NotNull TableVariant getTierFor(boolean weaponTable, boolean potionTable, boolean cauldron) {
        return weaponTable
                ? (potionTable ? (cauldron ? TableVariant.COMPLETE : TableVariant.WEAPON_POTION) : (cauldron ? TableVariant.WEAPON_CAULDRON : TableVariant.WEAPON))
                : (potionTable ? (cauldron ? TableVariant.POTION_CAULDRON : TableVariant.POTION) : (cauldron ? TableVariant.CAULDRON : TableVariant.SIMPLE));
    }

    private static Map<TableVariant, Map<Direction, VoxelShape>> createShapes() {
        Map<TableVariant, Map<Direction, VoxelShape>> shapes = new EnumMap<>(TableVariant.class);
        for (TableVariant variant : TableVariant.values()) {
            Map<Direction, VoxelShape> byFacing = new EnumMap<>(Direction.class);
            for (WorkstationShapePolicy.Facing facing : WorkstationShapePolicy.Facing.values()) {
                byFacing.put(direction(facing), shape(WorkstationShapePolicy.hunterTable(variant.getSerializedName(), facing)));
            }
            shapes.put(variant, Map.copyOf(byFacing));
        }
        return Map.copyOf(shapes);
    }

    private static VoxelShape shape(java.util.List<WorkstationShapePolicy.Box> boxes) {
        VoxelShape shape = Shapes.empty();
        for (WorkstationShapePolicy.Box box : boxes) {
            shape = Shapes.or(shape, Block.box(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
        }
        return shape;
    }

    private static Direction direction(WorkstationShapePolicy.Facing facing) {
        return switch (facing) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
        };
    }

    public enum TableVariant implements StringRepresentable {
        SIMPLE("simple", 0),
        WEAPON("weapon", 1),
        CAULDRON("cauldron", 1),
        POTION("potion", 1),
        WEAPON_CAULDRON("weapon_cauldron", 2),
        WEAPON_POTION("weapon_potion", 2),
        POTION_CAULDRON("potion_cauldron", 2),
        COMPLETE("complete", 3);

        private final String name;
        public final int tier;

        TableVariant(String name, int tier) {
            this.name = name;
            this.tier = tier;
        }

        @Override
        public @NotNull String getSerializedName() {
            return this.name;
        }
    }
}
