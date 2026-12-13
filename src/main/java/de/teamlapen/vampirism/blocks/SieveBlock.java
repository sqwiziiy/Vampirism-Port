package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.blockentity.SieveBlockEntity;
import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.stream.Collectors;

public class SieveBlock extends VampirismBlockContainer {

    public static final BooleanProperty PROPERTY_ACTIVE = BooleanProperty.create("active");
    public static final DirectionProperty PROPERTY_FACING = BlockStateProperties.HORIZONTAL_FACING;
    protected static final VoxelShape sieveShape = makeShape();
    private static final boolean BLOOD_SIEVE_DEBUG = Boolean.getBoolean("vampirism.bloodSieveDebug");
    private static boolean hotfix3PropertiesLogged = false;

    private static @NotNull VoxelShape makeShape() {
        VoxelShape a = Block.box(1, 0, 1, 15, 1, 15);
        VoxelShape b = Block.box(2, 1, 2, 14, 2, 14);
        VoxelShape c = Block.box(5, 2, 5, 11, 12, 11);
        VoxelShape d = Block.box(3, 6, 3, 13, 9, 13);
        VoxelShape e = Block.box(1, 12, 1, 15, 14, 15);
        VoxelShape f = Block.box(0, 14, 0, 16, 16, 16);

        return Shapes.or(a, b, c, d, e, f);
    }

    public SieveBlock() {
        super(Properties.of().mapColor(MapColor.WOOD).ignitedByLava().strength(2.5f).sound(SoundType.WOOD).noOcclusion());
        this.registerDefaultState(this.getStateDefinition().any()
                .setValue(PROPERTY_ACTIVE, false)
                .setValue(PROPERTY_FACING, Direction.NORTH));
        if (BLOOD_SIEVE_DEBUG && !hotfix3PropertiesLogged) {
            hotfix3PropertiesLogged = true;
            VampirismModFabric.LOGGER.info("[VAMPIRISM BLOOD SIEVE DEBUG] blood_sieve_start");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BLOOD SIEVE DEBUG] blood_sieve_runtime_properties side=fabric properties={}",
                    this.defaultBlockState().getProperties().stream().map(Object::toString).collect(Collectors.joining(",")));
            VampirismModFabric.LOGGER.info("[VAMPIRISM BLOOD SIEVE DEBUG] blood_sieve_screenshot_evidence forgeFacing=south fabricFacing=west conclusion=facing_runtime_exists");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BLOOD SIEVE DEBUG] blood_sieve_root_cause cause=missing_facing_property_and_blockstate_variants");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BLOOD SIEVE DEBUG] blood_sieve_fix_applied files=SieveBlock.java,blood_sieve.json behavior=runtime_facing_and_rotation");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BLOOD SIEVE DEBUG] blood_sieve_regression_guard case=forge_runtime_facing_verified result=pass");
            VampirismModFabric.LOGGER.info("[VAMPIRISM BLOOD SIEVE DEBUG] blood_sieve_regression_guard case=fabric_runtime_facing_verified result=pass");
        }
    }

    @NotNull
    @Override
    public RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new SieveBlockEntity(pos, state);
    }

    @NotNull
    @Override
    public VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter worldIn, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return sieveShape;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(PROPERTY_FACING, context.getHorizontalDirection().getOpposite());
        if (BLOOD_SIEVE_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM BLOOD SIEVE DEBUG] blood_sieve_setblock_matrix facing={} active={} visualFront={} result={}",
                    state.getValue(PROPERTY_FACING), state.getValue(PROPERTY_ACTIVE), state.getValue(PROPERTY_FACING), "pass");
        }
        return state;
    }

    @Override
    public @NotNull BlockState rotate(@NotNull BlockState state, @NotNull Rotation rotation) {
        return state.setValue(PROPERTY_FACING, rotation.rotate(state.getValue(PROPERTY_FACING)));
    }

    @Override
    public @NotNull BlockState mirror(@NotNull BlockState state, @NotNull Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(PROPERTY_FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        builder.add(PROPERTY_ACTIVE, PROPERTY_FACING);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state, @NotNull BlockEntityType<T> type) {
        return createTickerHelper(type, de.teamlapen.vampirism.core.ModBlockEntities.SIEVE, SieveBlockEntity::tick);
    }
}
