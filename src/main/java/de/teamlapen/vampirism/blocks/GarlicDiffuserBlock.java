package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.blockentity.GarlicDiffuserBlockEntity;
import de.teamlapen.vampirism.client.GarlicDiffuserClientBridgeManager;
import de.teamlapen.vampirism.client.IGarlicDiffuserClientBridge;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.entity.player.VampirismPlayerAttributes;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.util.DamageHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Phase 42: Proper port of GarlicDiffuserBlock from Forge.
 * Replaces the earlier VampirismHorizontalBlock stub so that the block entity is created.
 */
public class GarlicDiffuserBlock extends VampirismBlockContainer {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape SHAPE;

    static {
        VoxelShape base = Block.box(1, 0, 1, 15, 2, 15);
        VoxelShape body = Block.box(3, 2, 3, 13, 12, 13);
        SHAPE = Shapes.or(base, body);
    }

    private final Type type;

    public GarlicDiffuserBlock(Type type) {
        super(Properties.of()
                .mapColor(MapColor.STONE)
                .strength(40.0F, 1200.0F)
                .sound(SoundType.STONE)
                .noOcclusion());
        this.type = type;
        this.registerDefaultState(this.getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable BlockGetter world,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag advanced) {
        if (type == Type.WEAK || type == Type.IMPROVED) {
            tooltip.add(Component.translatable(getDescriptionId() + "." + type.getName())
                    .withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("block.vampirism.garlic_diffuser.tooltip1")
                .withStyle(ChatFormatting.GRAY));
        int radius = 1 + 2 * switch (type) {
            case WEAK -> VampirismConfig.BALANCE.hsGarlicDiffuserWeakDist.get();
            case NORMAL -> VampirismConfig.BALANCE.hsGarlicDiffuserNormalDist.get();
            case IMPROVED -> VampirismConfig.BALANCE.hsGarlicDiffuserEnhancedDist.get();
        };
        tooltip.add(Component.translatable("block.vampirism.garlic_diffuser.tooltip2", radius, radius)
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void attack(@NotNull BlockState state, @NotNull Level world, @NotNull BlockPos pos,
                       @NotNull Player player) {
        GarlicDiffuserBlockEntity tile = getTile(world, pos);
        if (tile != null) {
            tile.onTouched(player);
        }
    }

    @NotNull
    @Override
    public String getDescriptionId() {
        return "block.vampirism.garlic_diffuser";
    }

    @NotNull
    @Override
    public VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter world,
                               @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE;
    }

    @NotNull
    @Override
    public RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @NotNull
    @Override
    public BlockState mirror(@NotNull BlockState state, @NotNull Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        GarlicDiffuserBlockEntity tile = new GarlicDiffuserBlockEntity(pos, state);
        tile.setType(type);
        tile.initiateBootTimer();
        return tile;
    }

    @Override
    public void playerDestroy(@NotNull Level world, @NotNull Player player, @NotNull BlockPos pos,
                              @NotNull BlockState state, @Nullable BlockEntity te,
                              @NotNull ItemStack stack) {
        super.playerDestroy(world, player, pos, state, te, stack);
        if (te instanceof GarlicDiffuserBlockEntity diffuser) {
            diffuser.onTouched(player);
        }
    }

    @NotNull
    @Override
    public BlockState rotate(@NotNull BlockState state, @NotNull Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @NotNull
    @Override
    public InteractionResult use(@NotNull BlockState state, @NotNull Level world, @NotNull BlockPos pos,
                                 @NotNull Player player, @NotNull InteractionHand hand,
                                 @NotNull BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        player.awardStat(ModStats.interact_with_garlic_diffuser);
        if (!held.isEmpty() && ModItems.PURIFIED_GARLIC == held.getItem()) {
            if (!world.isClientSide) {
                GarlicDiffuserBlockEntity tile = getTile(world, pos);
                if (tile != null) {
                    if (tile.getFuelTime() > 0) {
                        player.sendSystemMessage(Component.translatable(
                                "block.vampirism.garlic_diffuser.already_fueled"));
                    } else {
                        tile.onFueled();
                        if (!player.isCreative()) held.shrink(1);
                        player.sendSystemMessage(Component.translatable(
                                "block.vampirism.garlic_diffuser.successfully_fueled"));
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (world.isClientSide) {
            GarlicDiffuserBlockEntity tile = getTile(world, pos);
            if (tile != null) {
                openGarlicDiffuserGuiClient(tile, getName());
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void openGarlicDiffuserGuiClient(@NotNull GarlicDiffuserBlockEntity blockEntity,
                                                    @NotNull Component title) {
        IGarlicDiffuserClientBridge bridge = GarlicDiffuserClientBridgeManager.getInstance();
        if (bridge != null) {
            bridge.openGui(blockEntity, title);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level,
                                                                   @NotNull BlockState state,
                                                                   @NotNull BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.GARLIC_DIFFUSER,
                GarlicDiffuserBlockEntity::tick);
    }

    @Nullable
    private GarlicDiffuserBlockEntity getTile(@NotNull BlockGetter world, @NotNull BlockPos pos) {
        BlockEntity be = world.getBlockEntity(pos);
        return be instanceof GarlicDiffuserBlockEntity g ? g : null;
    }

    public enum Type implements StringRepresentable {
        NORMAL("normal"), IMPROVED("improved"), WEAK("weak");

        private final String name;

        Type(String name) {
            this.name = name;
        }

        public @NotNull String getName() {
            return getSerializedName();
        }

        @NotNull
        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
