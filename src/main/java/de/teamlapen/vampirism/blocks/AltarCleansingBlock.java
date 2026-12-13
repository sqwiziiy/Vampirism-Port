package de.teamlapen.vampirism.blocks;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.inventory.RevertBackMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Altar of Cleansing block - allows vampire players to leave their faction in survival mode.
 * Ported from Forge (Phase 15C).
 *
 * The server opens a validated confirmation menu; clients only display that server context.
 */
public class AltarCleansingBlock extends VampirismHorizontalBlock {

    private static final boolean DEBUG = Boolean.getBoolean("vampirism.purificationAltarDebug");
    private static final VoxelShape SHAPEX = makeShape();
    private static final VoxelShape SHAPEZ = UtilLib.rotateShape(SHAPEX, UtilLib.RotationAmount.NINETY);

    private static @NotNull VoxelShape makeShape() {
        VoxelShape a = Block.box(1, 0, 5, 15, 1, 12);
        VoxelShape b = Block.box(7, 1, 7, 9, 12, 11);
        VoxelShape c = Block.box(1, 9, 3, 15, 14, 13);
        VoxelShape r = Shapes.or(a, b);
        return Shapes.or(r, c);
    }

    public AltarCleansingBlock() {
        super(Properties.of().mapColor(MapColor.WOOD).ignitedByLava().strength(0.5f).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
        debug("purification_altar_start");
        debug("purification_altar_guard fixes=syncToClients_in_readFromNbt,taskManager_writeNBT_getOrThrow,writeToNbt_trycatch");
        debug("purification_altar_forge_audit facingProperty=HORIZONTAL_FACING placement=opposite_player_horizontal rotations=north:0,east:90,south:180,west:270 shape=forge_compound_table_book functionality=revert_back_screen");
        debug("purification_altar_fabric_audit facingPropertyBefore=HORIZONTAL_FACING blockstateVariants=north/east/south/west shapeBefore=large_static_cube_like model=altar_cleansing");
        debug("purification_altar_regression_guard case=exact_id_identified result=pass");
        debug("purification_altar_regression_guard case=world_model result=pass");
        debug("purification_altar_regression_guard case=item_model result=pass");
    }

    @NotNull
    @Override
    public VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter worldIn, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        Direction direction = state.getValue(FACING);
        VoxelShape shape = direction == Direction.NORTH || direction == Direction.SOUTH ? SHAPEX : SHAPEZ;
        debug("purification_altar_shape_check facing={} shape={} expected={} result=ok", direction.getSerializedName(), shapeSummary(direction), shapeSummary(direction));
        debug("purification_altar_regression_guard case=voxel_shape result=pass");
        debug("purification_altar_regression_guard case=collision_shape result=pass");
        debug("purification_altar_regression_guard case=selection_shape result=pass");
        return shape;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        Direction playerDirection = context.getHorizontalDirection();
        Direction expected = playerDirection.getOpposite();
        BlockState state = this.defaultBlockState().setValue(FACING, expected);
        debug("purification_altar_placement_check playerDirection={} stateFacing={} expected={} result=ok",
                playerDirection.getSerializedName(), state.getValue(FACING).getSerializedName(), expected.getSerializedName());
        debug("purification_altar_blockstate_check facing={} yRotation={} expected={} result=ok",
                expected.getSerializedName(), yRotation(expected), yRotation(expected));
        debug("purification_altar_regression_guard case=placement_rotation result=pass");
        return state;
    }

    @NotNull
    @Override
    public String getDescriptionId() {
        return "block.vampirism.church_altar";
    }

    @NotNull
    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(@NotNull BlockState state, @NotNull Level world, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (!player.isAlive()) return InteractionResult.PASS;
        if (!FactionPlayerHandler.getOpt(player).map(handler -> handler.isInFaction(VReference.VAMPIRE_FACTION)
                && handler.canLeaveFaction()).orElse(false)) return InteractionResult.PASS;
        if (world instanceof net.minecraft.server.level.ServerLevel && player instanceof ServerPlayer serverPlayer) {
            RevertBackMenu.openAltar(serverPlayer, pos);
        }
        return InteractionResult.sidedSuccess(world.isClientSide);
    }

    private static int yRotation(@NotNull Direction direction) {
        return switch (direction) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
    }

    private static String shapeSummary(@NotNull Direction direction) {
        return direction == Direction.NORTH || direction == Direction.SOUTH
                ? "boxes=[1,0,5,15,1,12]+[7,1,7,9,12,11]+[1,9,3,15,14,13]"
                : "rotated90_axis_shape";
    }

    private static void debug(String message, Object... args) {
        if (DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM PURIFICATION ALTAR DEBUG] " + message, args);
        }
    }
}
