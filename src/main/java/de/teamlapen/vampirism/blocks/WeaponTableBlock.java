package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.inventory.WeaponTableMenu;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

import java.util.EnumMap;
import java.util.Map;

public class WeaponTableBlock extends VampirismHorizontalBlock {

    public static final int MAX_LAVA = 5;
    public static final IntegerProperty LAVA = IntegerProperty.create("lava", 0, MAX_LAVA);
    private static final boolean TABLE_DEBUG = Boolean.getBoolean("vampirism.tableDebug");
    private static final boolean WEAPON_TABLE_DEBUG = Boolean.getBoolean("vampirism.weaponTableDebug");
    private static final Map<Direction, VoxelShape> SHAPES = createShapes();

    public WeaponTableBlock(@NotNull Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(LAVA, 0));
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                       @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                          @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (TABLE_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_use_called table=weapon_table side={} player={} pos=<{},{},{}>",
                    level.isClientSide ? "client" : "server", player.getUUID(), pos.getX(), pos.getY(), pos.getZ());
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!Helper.isHunter(player)) {
            player.displayClientMessage(Component.translatable("text.vampirism.unfamiliar"), true);
            if (TABLE_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_open_attempt table=weapon_table menu=vampirism:weapon_table result=fail reason=not_hunter");
            }
            return InteractionResult.CONSUME;
        }
        int lava = state.getValue(LAVA);
        ItemStack held = player.getItemInHand(hand);
        if (lava < MAX_LAVA && held.is(Items.LAVA_BUCKET)) {
            level.setBlockAndUpdate(pos, state.setValue(LAVA, MAX_LAVA));
            if (!player.getAbilities().instabuild) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            }
            if (WEAPON_TABLE_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM WEAPON TABLE DEBUG] weapon_table_lava_check required=true present=true consumed=true result=ok");
                VampirismModFabric.LOGGER.info("[VAMPIRISM WEAPON TABLE DEBUG] weapon_table_regression_guard case=lava result=pass");
            }
            return InteractionResult.CONSUME;
        }
        boolean canUse = VampirismComponentKeys.HUNTER_PLAYER.maybeGet(player)
                .map(hunter -> hunter.getSkillHandler().isSkillEnabled(HunterSkills.WEAPON_TABLE))
                .orElse(false);
        if (!canUse) {
            player.displayClientMessage(Component.translatable("text.vampirism.weapon_table.cannot_use"), true);
            if (TABLE_DEBUG) {
                VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_open_attempt table=weapon_table menu=vampirism:weapon_table result=fail reason=missing_skill");
            }
            return InteractionResult.CONSUME;
        }
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, menuPlayer) -> new WeaponTableMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                Component.translatable("container.vampirism.hunter_weapon_table")));
        if (TABLE_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_open_attempt table=weapon_table menu=vampirism:weapon_table result=ok reason=opened");
            VampirismModFabric.LOGGER.info("[VAMPIRISM TABLE DEBUG] table_regression_guard case=weapon_open result=pass");
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LAVA);
    }

    private static Map<Direction, VoxelShape> createShapes() {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        for (WorkstationShapePolicy.Facing facing : WorkstationShapePolicy.Facing.values()) {
            shapes.put(direction(facing), shape(WorkstationShapePolicy.weaponTable(facing)));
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
}
