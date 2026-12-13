package de.teamlapen.vampirism.blocks;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.blockentity.CoffinBlockEntity;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/**
 * A two-block-tall (FOOT + HEAD) coffin that acts as a vampire sleeping block.
 *
 * <p>Phase 11C — ported from Forge {@code de.teamlapen.vampirism.blocks.CoffinBlock}.
 *
 * <p><b>Forge → Fabric adaptations:</b>
 * <ul>
 *   <li>{@code extends VampirismBlockContainer} → {@code extends BaseEntityBlock} (vanilla base).</li>
 *   <li>{@code isBed()} (Forge-only) removed; use {@link net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents#ALLOW_BED}
 *       registered in {@link de.teamlapen.vampirism.VampirismModFabric}.</li>
 *   <li>{@code getBedDirection()} (Forge-only) removed; use
 *       {@link net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents#MODIFY_SLEEPING_DIRECTION}.</li>
 *   <li>{@code getRespawnPosition()} (Forge-only override) made into a plain public helper method.</li>
 *   <li>{@code ModTiles.COFFIN.get()} → {@link ModBlockEntities#COFFIN}.</li>
 *   <li>{@code VampirismPlayerAttributes.get(player).vampireLevel == 0} →
 *       {@link VampirePlayer#getOpt(Player)} check.</li>
 *   <li>{@code player.awardStat(ModStats.interact_with_coffin)} — deferred (ModStats not yet ported).</li>
 *   <li>{@code player.startSleepInBed(pos)} — replaced with {@code player.startSleeping(pos)};
 *       Fabric patches {@code startSleeping()} to work for non-{@link BedBlock} blocks when
 *       {@link net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents#ALLOW_BED} returns SUCCESS.</li>
 *   <li>{@code getTicker()} returns {@code null} — lid animation deferred (no BER in Phase 11C).</li>
 *   <li>{@code RenderShape.ENTITYBLOCK_ANIMATED} → {@code RenderShape.INVISIBLE} (no BER registered).</li>
 * </ul>
 */
public class CoffinBlock extends BaseEntityBlock {

    /** All registered coffin colour variants keyed by DyeColor. Populated during registration. */
    public static final Map<DyeColor, CoffinBlock> COFFIN_BLOCKS = new HashMap<>();

    public static final String name = "coffin";
    public static final EnumProperty<CoffinPart>  PART   = EnumProperty.create("part", CoffinPart.class);
    public static final BooleanProperty           CLOSED   = BooleanProperty.create("closed");
    public static final BooleanProperty           VERTICAL = BooleanProperty.create("vertical");

    private static final ShapeTable shapes = new ShapeTable();

    // ── Static query helpers ──────────────────────────────────────────────────

    public static boolean isOccupied(@NotNull BlockGetter world, @NotNull BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof CoffinBlock && state.getValue(BedBlock.OCCUPIED);
    }

    public static boolean isClosed(@NotNull BlockGetter world, @NotNull BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof CoffinBlock && state.getValue(CLOSED);
    }

    public static boolean isHead(@NotNull BlockGetter world, @NotNull BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof CoffinBlock && state.getValue(PART) == CoffinPart.HEAD;
    }

    private static Direction getDirectionToOther(CoffinPart type, @NotNull Direction facing) {
        return type == CoffinPart.FOOT ? facing : facing.getOpposite();
    }

    // ── Fields ────────────────────────────────────────────────────────────────

    private final DyeColor color;

    // ── Constructor ───────────────────────────────────────────────────────────

    public CoffinBlock(DyeColor color) {
        super(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(0.2f)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY)
                .ignitedByLava());
        this.registerDefaultState(this.getStateDefinition().any()
                .setValue(BedBlock.OCCUPIED, Boolean.FALSE)
                .setValue(PART, CoffinPart.FOOT)
                .setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(CLOSED, false)
                .setValue(VERTICAL, false));
        this.color = color;
        COFFIN_BLOCKS.put(color, this);
    }

    // ── BlockEntity ───────────────────────────────────────────────────────────

    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new CoffinBlockEntity(pos, state, this.color);
    }

    /**
     * Client ticker for the lid animation. Only the HEAD block entity renders
     * the full two-block coffin, so ticking only the head avoids duplicate state.
     */
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, @NotNull BlockState state,
                                                                   @NotNull BlockEntityType<T> blockEntity) {
        if (!level.isClientSide || state.getValue(PART) != CoffinPart.HEAD) {
            return null;
        }
        return createTickerHelper(blockEntity, ModBlockEntities.COFFIN, CoffinBlockEntity::clientTickHead);
    }

    // ── Render ────────────────────────────────────────────────────────────────

    /**
     * INVISIBLE because no BlockEntityRenderer is registered in Phase 11C.
     * Forge used ENTITYBLOCK_ANIMATED. Change to ENTITYBLOCK_ANIMATED when BER is added.
     */
    @NotNull
    @Override
    public RenderShape getRenderShape(@NotNull BlockState state) {
        // ENTITYBLOCK_ANIMATED: Delegates rendering to CoffinBlockEntityRenderer
        // This allows custom rendering with lid animation and color variants
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    // ── State / Placement ─────────────────────────────────────────────────────

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING, BedBlock.OCCUPIED, PART, CLOSED, VERTICAL);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        Direction facing   = context.getHorizontalDirection();
        boolean   vertical = context.getClickedFace().getAxis() != Direction.Axis.Y;
        BlockPos  pos      = context.getClickedPos();
        BlockPos  headPos  = pos.relative(vertical ? Direction.UP : facing);
        return context.getLevel().getBlockState(headPos).canBeReplaced(context)
                ? this.defaultBlockState()
                      .setValue(HORIZONTAL_FACING, facing)
                      .setValue(VERTICAL, vertical)
                : null;
    }

    @Override
    public void setPlacedBy(@NotNull Level worldIn, @NotNull BlockPos pos, @NotNull BlockState state,
                             @Nullable LivingEntity entity, @NotNull ItemStack itemStack) {
        super.setPlacedBy(worldIn, pos, state, entity, itemStack);
        if (!worldIn.isClientSide) {
            BlockPos headPos = getOtherPos(pos, state);
            worldIn.setBlock(headPos, state.setValue(PART, CoffinPart.HEAD), 3);
            worldIn.blockUpdated(pos, Blocks.AIR);
            state.updateNeighbourShapes(worldIn, pos, 3);
        }
    }

    @NotNull
    @Override
    public BlockState updateShape(@NotNull BlockState stateIn, @NotNull Direction facing,
                                  @NotNull BlockState facingState, @NotNull LevelAccessor worldIn,
                                  @NotNull BlockPos currentPos, @NotNull BlockPos facingPos) {
        Direction other = getDirectionToOther(
                stateIn.getValue(PART),
                stateIn.getValue(VERTICAL) ? Direction.UP : stateIn.getValue(HORIZONTAL_FACING));
        if (facing == other) {
            return facingState.getBlock() == this && facingState.getValue(PART) != stateIn.getValue(PART)
                    ? stateIn.setValue(BedBlock.OCCUPIED, facingState.getValue(BedBlock.OCCUPIED))
                    : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(stateIn, facing, facingState, worldIn, currentPos, facingPos);
    }

    // ── Creative break ────────────────────────────────────────────────────────

    @Override
    public void playerWillDestroy(@NotNull Level worldIn, BlockPos pos, BlockState state, @NotNull Player player) {
        // In creative mode, also destroy the head block (otherwise only foot is removed
        // and head turns to air via updateShape without dropping an item).
        if (!worldIn.isClientSide && player.isCreative()) {
            CoffinPart part = state.getValue(PART);
            if (part == CoffinPart.FOOT) {
                BlockPos headPos = getOtherPos(pos, state);
                BlockState headState = worldIn.getBlockState(headPos);
                if (headState.getBlock() == this && headState.getValue(PART) == CoffinPart.HEAD) {
                    worldIn.setBlock(headPos, Blocks.AIR.defaultBlockState(), 35);
                    worldIn.levelEvent(player, 2001, headPos, Block.getId(headState));
                }
            }
        }
        super.playerWillDestroy(worldIn, pos, state, player);
    }

    // ── Interaction ───────────────────────────────────────────────────────────

    @NotNull
    @Override
    public InteractionResult use(@NotNull BlockState state, @NotNull Level worldIn, @NotNull BlockPos pos,
                                  @NotNull Player player, @NotNull InteractionHand hand,
                                  @NotNull BlockHitResult hit) {
        if (worldIn.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        // Always navigate to the HEAD block so all state checks are consistent.
        if (state.getValue(PART) != CoffinPart.HEAD) {
            pos   = getOtherPos(pos, state);
            state = worldIn.getBlockState(pos);
            if (!state.is(this)) {
                return InteractionResult.CONSUME;
            }
        }

        // Note: ModStats.interact_with_coffin — deferred (ModStats not yet ported).

        if (player.isShiftKeyDown() && !state.getValue(BedBlock.OCCUPIED)) {
            // Shift-click toggles the lid (open/close) when unoccupied.
            boolean newClosed = !state.getValue(CLOSED);
            worldIn.setBlock(pos, state.setValue(CLOSED, newClosed), 3);
            BlockPos otherPos = getOtherPos(pos, state);
            worldIn.setBlock(otherPos, worldIn.getBlockState(otherPos).setValue(CLOSED, newClosed), 3);
            return InteractionResult.CONSUME;
        }

        if (!VampirePlayer.getOpt(player).map(vp -> vp.getLevel() > 0).orElse(false)) {
            player.displayClientMessage(
                    Component.translatable("text.vampirism.coffin.cant_use"), true);
            return InteractionResult.CONSUME;
        }

        if (state.getValue(BedBlock.OCCUPIED)) {
            player.displayClientMessage(
                    Component.translatable("text.vampirism.coffin.occupied"), true);
            return InteractionResult.CONSUME;
        }

        if (state.getValue(CLOSED)) {
            player.displayClientMessage(
                    Component.translatable("text.vampirism.coffin.closed"), true);
            return InteractionResult.CONSUME;
        }

        // Coffins explode in dimensions where bed-sleeping is not allowed (e.g. Nether, End).
        if (!BedBlock.canSetSpawn(worldIn)) {
            worldIn.removeBlock(pos, false);
            BlockPos adjacent = pos.relative(
                    state.getValue(VERTICAL) ? Direction.DOWN : state.getValue(HORIZONTAL_FACING).getOpposite());
            if (worldIn.getBlockState(adjacent).is(this)) {
                worldIn.removeBlock(adjacent, false);
            }
            Vec3 centre = pos.getCenter();
            worldIn.explode(null, worldIn.damageSources().badRespawnPointExplosion(centre),
                    null, centre, 5.0F, true, Level.ExplosionInteraction.BLOCK);
            return InteractionResult.CONSUME;
        }

        // Duplicate occupied check (matches Forge; unreachable in normal gameplay but guards edge cases).
        if (state.getValue(BedBlock.OCCUPIED)) {
            player.displayClientMessage(
                    Component.translatable("text.vampirism.coffin.occupied"), true);
            return InteractionResult.CONSUME;
        }

        // ── Start sleeping ───────────────────────────────────────────────────
        // Fabric's EntitySleepEvents allow this non-BedBlock to use the vanilla
        // Player.startSleepInBed path, preserving Forge's sleep-result messages
        // and the inverted day-only coffin sleep condition.
        final BlockPos   finalPos   = pos;
        final BlockState finalState = state;

        BlockPos sleepPos = finalState.getValue(VERTICAL) ? finalPos.below() : finalPos;
        player.startSleepInBed(sleepPos).ifLeft(sleepProblem -> {
            if (sleepProblem != null) {
                player.displayClientMessage(getSleepProblemMessage(sleepProblem), true);
            }
        }).ifRight(unit -> {
            setCoffinSleepPosition(player, finalPos, finalState);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.setRespawnPosition(
                        worldIn.dimension(), finalPos, serverPlayer.getYRot(), false, true);
            }
        });

        return InteractionResult.CONSUME;
    }

    private static @NotNull Component getSleepProblemMessage(@NotNull Player.BedSleepingProblem sleepProblem) {
        return switch (sleepProblem) {
            case NOT_POSSIBLE_NOW -> Component.translatable("text.vampirism.coffin.no_sleep");
            case TOO_FAR_AWAY -> Component.translatable("text.vampirism.coffin.too_far_away");
            case OBSTRUCTED -> Component.translatable("text.vampirism.coffin.obstructed");
            default -> sleepProblem.getMessage();
        };
    }

    // ── Sleep helpers (also used by EntitySleepEvents) ────────────────────────

    /**
     * Sets the exact in-world position and bounding box of the sleeping player inside the coffin.
     * Called after {@code player.startSleeping()} from {@link #use} and may also be called
     * from the {@link net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents#START_SLEEPING} event.
     */
    public static void setCoffinSleepPosition(@NotNull Player player, @NotNull BlockPos blockPos,
                                               @NotNull BlockState state) {
        if (state.getValue(VERTICAL)) {
            player.setPose(Pose.STANDING);
            double x, z;
            switch (state.getValue(HORIZONTAL_FACING)) {
                case NORTH -> { x = 0.5; z = 0.3; player.yBodyRot = player.yHeadRot = 0;   }
                case EAST  -> { x = 0.7; z = 0.5; player.yBodyRot = player.yHeadRot = 90;  }
                case SOUTH -> { x = 0.5; z = 0.7; player.yBodyRot = player.yHeadRot = 180; }
                case WEST  -> { x = 0.3; z = 0.5; player.yBodyRot = player.yHeadRot = 270; }
                default    -> { return; }
            }
            player.setPos(blockPos.getX() + x, blockPos.getY() - 0.05, blockPos.getZ() + z);
            player.setBoundingBox(new AABB(
                    blockPos.getX() + x - 0.2, blockPos.getY() + 0.15, blockPos.getZ() + z - 0.2,
                    blockPos.getX() + x + 0.2, blockPos.getY() + 1.3,  blockPos.getZ() + z + 0.2));
        } else {
            player.setPos(blockPos.getX() + 0.5, blockPos.getY() + 0.2, blockPos.getZ() + 0.5);
            // Deflate the bounding box — entity.dimensions is Forge-only; use current AABB post-setPos.
            player.setBoundingBox(player.getBoundingBox().deflate(0.3));
        }
    }

    /**
     * Returns the respawn / wake-up position for the coffin.
     *
     * <p>This is a public helper — it is NOT a {@code @Override} because
     * {@code Block.getRespawnPosition()} is a Forge-only extension method absent from Fabric/vanilla.
     * It IS used by the {@link net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents#MODIFY_WAKE_UP_POSITION}
     * event callback registered in {@link de.teamlapen.vampirism.VampirismModFabric}.
     */
    public Optional<Vec3> getRespawnPosition(BlockState state, EntityType<?> type, LevelReader levelReader,
                                              BlockPos pos, float orientation, @Nullable LivingEntity entity) {
        return CoffinRespawnPosition.fromBlockState(state, pos);
    }

    // ── Occupation state (called by EntitySleepEvents.SET_BED_OCCUPATION_STATE) ──

    /**
     * Sets OCCUPIED and CLOSED states on both coffin halves when sleep starts/ends.
     *
     * <p>Called from the Fabric {@link net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents#SET_BED_OCCUPATION_STATE}
     * callback registered in {@link de.teamlapen.vampirism.VampirismModFabric}.
     * Always call with the HEAD block's pos/state.
     *
     * @param state    HEAD block state
     * @param world    the world
     * @param pos      HEAD block pos
     * @param sleeper  the entity that is sleeping or waking
     * @param occupied {@code true} when the player starts sleeping, {@code false} when they wake
     */
    public void setBedOccupied(BlockState state, @NotNull Level world, @NotNull BlockPos pos,
                                LivingEntity sleeper, boolean occupied) {
        BlockState headCurrent = world.getBlockState(pos);
        if (headCurrent.getBlock() == this) {
            world.setBlock(pos,
                    headCurrent.setValue(BedBlock.OCCUPIED, occupied).setValue(CLOSED, occupied), 3);
        }
        // Sync CLOSED to the FOOT half.
        // OCCUPIED on FOOT is updated via updateShape triggered by the HEAD setBlock above.
        BlockPos footPos = getOtherPos(pos, state.getBlock() == this ? state : headCurrent);
        BlockState footState = world.getBlockState(footPos);
        if (footState.getBlock() == this) {
            world.setBlock(footPos, footState.setValue(CLOSED, occupied), 3);
        }
    }

    // ── Geometry ─────────────────────────────────────────────────────────────

    @Override
    public boolean isPathfindable(@NotNull BlockState state, @NotNull BlockGetter worldIn,
                                   @NotNull BlockPos pos, @NotNull PathComputationType type) {
        return false;
    }

    @NotNull
    @Override
    public VoxelShape getShape(@NotNull BlockState state, BlockGetter worldIn, BlockPos pos,
                                CollisionContext context) {
        return shapes.getShape(state.getValue(PART), state.getValue(CLOSED),
                state.getValue(VERTICAL), state.getValue(HORIZONTAL_FACING));
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public DyeColor getColor() {
        return color;
    }

    /**
     * Returns the position of the other coffin half.
     *
     * <ul>
     *   <li>Vertical: FOOT.above() = HEAD; HEAD.below() = FOOT.</li>
     *   <li>Horizontal: FOOT + facing = HEAD; HEAD + facing.opposite = FOOT.</li>
     * </ul>
     */
    public @NotNull BlockPos getOtherPos(@NotNull BlockPos pos, @NotNull BlockState state) {
        if (state.getValue(VERTICAL)) {
            return state.getValue(PART) == CoffinPart.FOOT ? pos.above() : pos.below();
        }
        if (state.getValue(PART) == CoffinPart.FOOT) {
            return pos.relative(state.getValue(HORIZONTAL_FACING));
        }
        return pos.relative(state.getValue(HORIZONTAL_FACING).getOpposite());
    }

    // ── Enums ─────────────────────────────────────────────────────────────────

    public enum CoffinPart implements StringRepresentable {
        HEAD("head"),
        FOOT("foot");

        private final String name;

        CoffinPart(String name) { this.name = name; }

        @NotNull @Override public String getSerializedName() { return this.name; }
        @Override public String toString()                   { return this.name; }
    }

    // ── Shape table ───────────────────────────────────────────────────────────

    /**
     * Precomputes VoxelShapes for all combinations of (part × closed × vertical × facing).
     * Ported 1-to-1 from Forge; uses {@link UtilLib#rollShape} and {@link UtilLib#rotateShape}.
     */
    public static class ShapeTable {

        private final VoxelShape[][][][] shapes;

        public ShapeTable() {
            this.shapes = buildShapes();
        }

        public VoxelShape getShape(CoffinPart part, boolean closed, boolean vertical,
                                   @NotNull Direction facing) {
            return shapes[part.ordinal()][closed ? 1 : 0][vertical ? 1 : 0][facing.get2DDataValue()];
        }

        private VoxelShape[][][][] buildShapes() {
            VoxelShape shape = Shapes.empty();
            shape = Shapes.join(shape, Shapes.box(0, 0, 0, 1, 0.0625, 2), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.90625, 0.0625, 0.046875, 0.96875, 0.1875, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.875, 0.1875, 1.375, 0.9375, 0.375, 1.875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.875, 0.1875, 0.75, 0.9375, 0.375, 1.25), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.875, 0.1875, 0.125, 0.9375, 0.375, 0.625), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.25, 0.1875, 1.875, 0.75, 0.375, 1.9375), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.0625, 0.1875, 0.125, 0.125, 0.375, 0.625), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.0625, 0.1875, 0.75, 0.125, 0.375, 1.25), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.0625, 0.1875, 1.375, 0.125, 0.375, 1.875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.25, 0.1875, 0.0625, 0.75, 0.375, 0.125), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.03125, 0.0625, 0.046875, 0.09375, 0.1875, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.09375, 0.0625, 1.921875, 0.90625, 0.1875, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.09375, 0.0625, 0.046875, 0.90625, 0.1875, 0.09375), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.90625, 0.1875, 1.875, 0.96875, 0.375, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.90625, 0.1875, 1.25, 0.96875, 0.375, 1.375), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.90625, 0.1875, 0.625, 0.96875, 0.375, 0.75), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.90625, 0.1875, 0.046875, 0.96875, 0.375, 0.125), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.03125, 0.1875, 0.046875, 0.09375, 0.375, 0.125), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.03125, 0.1875, 0.625, 0.09375, 0.375, 0.75), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.03125, 0.1875, 1.25, 0.09375, 0.375, 1.375), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.03125, 0.1875, 1.875, 0.09375, 0.375, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.09375, 0.1875, 1.921875, 0.25, 0.375, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.75, 0.1875, 1.921875, 0.90625, 0.375, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.75, 0.1875, 0.046875, 0.90625, 0.375, 0.09375), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.09375, 0.1875, 0.046875, 0.25, 0.375, 0.09375), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.09375, 0.375, 0.046875, 0.90625, 0.5, 0.09375), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.03125, 0.375, 0.046875, 0.09375, 0.5, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.09375, 0.375, 1.921875, 0.90625, 0.5, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.90625, 0.375, 0.046875, 0.96875, 0.5, 1.96875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.90625, 0.5, 0, 1, 0.5625, 2), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0, 0.5, 0, 0.09375, 0.5625, 2), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.09375, 0.5, 1.921875, 0.90625, 0.5625, 2), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.09375, 0.5, 0, 0.90625, 0.5625, 0.09375), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.09375, 0.0625, 0.09375, 0.140625, 0.546875, 1.921875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.859375, 0.0625, 0.09375, 0.90625, 0.546875, 1.921875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.140625, 0.0625, 1.859375, 0.859375, 0.546875, 1.921875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.140625, 0.0625, 0.09375, 0.859375, 0.546875, 0.15625), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.1875, 0.125, 0.1875, 0.8125, 0.3125, 0.5), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.203125, 0.203125, 0.4375, 0.796875, 0.34375, 0.5625), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.203125, 0.203125, 0.171875, 0.796875, 0.328125, 0.296875), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.9375, 0.09375, 0.25, 1, 0.15625, 0.5), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.9375, 0.09375, 0.875, 1, 0.15625, 1.125), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0.9375, 0.09375, 1.5, 1, 0.15625, 1.75), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0, 0.09375, 1.5, 0.0625, 0.15625, 1.75), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0, 0.09375, 0.875, 0.0625, 0.15625, 1.125), BooleanOp.OR);
            shape = Shapes.join(shape, Shapes.box(0, 0.09375, 0.25, 0.0625, 0.15625, 0.5), BooleanOp.OR);

            VoxelShape lidShape = Shapes.empty();
            lidShape = Shapes.join(lidShape, Shapes.box(0, 0.5625, 0, 0.09375, 0.625, 2), BooleanOp.OR);
            lidShape = Shapes.join(lidShape, Shapes.box(0.09375, 0.5625, 0, 0.90625, 0.625, 0.078125), BooleanOp.OR);
            lidShape = Shapes.join(lidShape, Shapes.box(0.90625, 0.5625, 0, 1, 0.625, 2), BooleanOp.OR);
            lidShape = Shapes.join(lidShape, Shapes.box(0.09375, 0.5625, 1.90625, 0.90625, 0.625, 2), BooleanOp.OR);
            lidShape = Shapes.join(lidShape, Shapes.box(0.09375, 0.625, 0.0625, 0.90625, 0.6875, 1.921875), BooleanOp.OR);

            VoxelShape head    = Shapes.join(shape,    Shapes.box(0, 0, 0, 1, 1, 1), BooleanOp.AND);
            VoxelShape foot    = Shapes.join(shape,    Shapes.box(0, 0, 1, 1, 1, 2), BooleanOp.AND).move(0, 0, -1);
            VoxelShape lidHead = Shapes.join(lidShape, Shapes.box(0, 0, 0, 1, 1, 1), BooleanOp.AND);
            VoxelShape lidFoot = Shapes.join(lidShape, Shapes.box(0, 0, 1, 1, 1, 2), BooleanOp.AND).move(0, 0, -1);

            VoxelShape[][][][] shapes = new VoxelShape[2][][][];
            shapes[CoffinPart.HEAD.ordinal()] = buildShapePart(head, lidHead);
            shapes[CoffinPart.FOOT.ordinal()] = buildShapePart(foot, lidFoot);
            return shapes;
        }

        private VoxelShape[][][] buildShapePart(VoxelShape shape, @NotNull VoxelShape shapeLid) {
            VoxelShape[][][] shapes = new VoxelShape[2][][];
            shapes[0] = buildShapeClosed(shape, shapeLid, false);
            shapes[1] = buildShapeClosed(shape, shapeLid, true);
            return shapes;
        }

        private VoxelShape[][] buildShapeClosed(VoxelShape shape, @NotNull VoxelShape shapeLid, boolean closed) {
            if (closed) {
                shape = Shapes.or(shape, shapeLid);
            }
            VoxelShape[][] shapes = new VoxelShape[2][];
            shapes[0] = buildShapeVertical(shape, false);
            shapes[1] = buildShapeVertical(shape, true);
            return shapes;
        }

        private VoxelShape[] buildShapeVertical(VoxelShape shape, boolean vertical) {
            if (vertical) {
                shape = UtilLib.rollShape(shape, Direction.NORTH);
            }
            VoxelShape[] shapes = new VoxelShape[4];
            VoxelShape finalShape = shape;
            Direction.Plane.HORIZONTAL.stream().forEach(dir ->
                    shapes[dir.get2DDataValue()] = buildShapeDirectional(finalShape, dir));
            return shapes;
        }

        private VoxelShape buildShapeDirectional(@NotNull VoxelShape shape, @NotNull Direction direction) {
            return switch (direction) {
                case NORTH -> shape;
                case EAST  -> UtilLib.rotateShape(shape, UtilLib.RotationAmount.NINETY);
                case SOUTH -> UtilLib.rotateShape(shape, UtilLib.RotationAmount.HUNDRED_EIGHTY);
                case WEST  -> UtilLib.rotateShape(shape, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY);
                default    -> throw new IllegalArgumentException("Wrong direction argument: " + direction);
            };
        }
    }
}
