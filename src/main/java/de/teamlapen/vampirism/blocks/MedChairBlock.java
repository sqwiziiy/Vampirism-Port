package de.teamlapen.vampirism.blocks;

import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.entity.factions.IFactionPlayerHandler;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.effects.SanguinareEffect;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MedChairBlock extends VampirismHorizontalBlock {

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    private static final @NotNull VoxelShape SHAPE_TOP = box(2, 6, 0, 14, 16, 16);
    private static final @NotNull VoxelShape SHAPE_BOTTOM = box(1, 1, 0, 15, 10, 16);

    private final @NotNull VoxelShape northBottom;
    private final @NotNull VoxelShape eastBottom;
    private final @NotNull VoxelShape southBottom;
    private final @NotNull VoxelShape westBottom;
    private final @NotNull VoxelShape northTop;
    private final @NotNull VoxelShape eastTop;
    private final @NotNull VoxelShape southTop;
    private final @NotNull VoxelShape westTop;

    public MedChairBlock(@NotNull Properties properties) {
        super(properties.noOcclusion());
        this.registerDefaultState(this.defaultBlockState().setValue(PART, Part.BOTTOM));
        this.northBottom = SHAPE_BOTTOM;
        this.eastBottom = UtilLib.rotateShape(northBottom, UtilLib.RotationAmount.NINETY);
        this.southBottom = UtilLib.rotateShape(northBottom, UtilLib.RotationAmount.HUNDRED_EIGHTY);
        this.westBottom = UtilLib.rotateShape(northBottom, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY);
        this.northTop = SHAPE_TOP;
        this.eastTop = UtilLib.rotateShape(northTop, UtilLib.RotationAmount.NINETY);
        this.southTop = UtilLib.rotateShape(northTop, UtilLib.RotationAmount.HUNDRED_EIGHTY);
        this.westTop = UtilLib.rotateShape(northTop, UtilLib.RotationAmount.TWO_HUNDRED_SEVENTY);
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                          @NotNull Player player, @NotNull InteractionHand hand,
                                          @NotNull BlockHitResult hit) {
        if (player.isAlive()) {
            ItemStack stack = player.getItemInHand(hand);
            player.awardStat(ModStats.interact_with_injection_chair);
            if (handleInjections(player, level, stack, pos, hand)) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    player.getInventory().removeItem(stack);
                }
            }
        } else if (level.isClientSide) {
            player.displayClientMessage(Component.translatable("text.vampirism.need_item_to_use",
                    Component.translatable((new ItemStack(ModItems.INJECTION_GARLIC).getDescriptionId()))), true);
        }
        return InteractionResult.SUCCESS;
    }

    private boolean handleInjections(@NotNull Player player, @NotNull Level level, @NotNull ItemStack stack,
                                     @NotNull BlockPos pos, @NotNull InteractionHand hand) {
        return FactionPlayerHandler.getOpt(player).map(handler -> {
            IPlayableFaction<?> faction = handler.getCurrentFaction();
            if (stack.getItem() == ModItems.INJECTION_GARLIC) {
                return handleGarlicInjection(player, level, handler, faction);
            }
            if (stack.getItem() == ModItems.INJECTION_SANGUINARE) {
                return handleSanguinareInjection(level, pos, player, handler, faction, hand);
            }
            return false;
        }).orElse(false);
    }

    private boolean handleGarlicInjection(@NotNull Player player, @NotNull Level level,
                                          @NotNull IFactionPlayerHandler handler,
                                          @Nullable IPlayableFaction<?> currentFaction) {
        if (handler.canJoin(VReference.HUNTER_FACTION)) {
            if (!level.isClientSide) {
                handler.joinFaction(VReference.HUNTER_FACTION);
                player.addEffect(new MobEffectInstance(ModEffects.POISON.get(), 200, 1));
            }
            return true;
        }
        if (currentFaction != null && !level.isClientSide) {
            player.sendSystemMessage(Component.translatable("text.vampirism.med_chair_other_faction", currentFaction.getName()));
        }
        return false;
    }

    private boolean handleSanguinareInjection(@NotNull Level level, @NotNull BlockPos pos, @NotNull Player player,
                                              @NotNull IFactionPlayerHandler handler,
                                              @Nullable IPlayableFaction<?> currentFaction,
                                              @NotNull InteractionHand hand) {
        if (VReference.VAMPIRE_FACTION.equals(currentFaction)) {
            player.displayClientMessage(Component.translatable("text.vampirism.already_vampire"), false);
            return false;
        }
        if (VReference.HUNTER_FACTION.equals(currentFaction)) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                de.teamlapen.vampirism.inventory.RevertBackMenu.openChair(serverPlayer, pos, hand);
            }
            return false;
        }
        if (currentFaction == null && handler.canJoin(VReference.VAMPIRE_FACTION)) {
            if (VampirismConfig.SERVER.disableFangInfection.get()) {
                player.displayClientMessage(Component.translatable("text.vampirism.deactivated_by_serveradmin"), true);
            } else if (!level.isClientSide) {
                SanguinareEffect.addRandom(player, true, true);
                player.addEffect(new MobEffectInstance(ModEffects.POISON.get(), 60));
                return true;
            }
        }
        return false;
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos,
                                        @NotNull CollisionContext context) {
        boolean bottom = state.getValue(PART) == Part.BOTTOM;
        return switch (state.getValue(FACING)) {
            case EAST -> bottom ? eastBottom : eastTop;
            case SOUTH -> bottom ? southBottom : southTop;
            case WEST -> bottom ? westBottom : westTop;
            default -> bottom ? northBottom : northTop;
        };
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        BlockPos pos = context.getClickedPos();
        BlockPos topPos = pos.relative(facing);
        return context.getLevel().getBlockState(topPos).canBeReplaced(context)
                ? this.defaultBlockState().setValue(FACING, facing.getOpposite()).setValue(PART, Part.BOTTOM)
                : null;
    }

    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                            @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            BlockPos otherPos = pos.relative(getOtherBlockDirection(state));
            level.setBlock(otherPos, state.setValue(PART, Part.TOP), 3);
            level.blockUpdated(pos, Blocks.AIR);
            state.updateNeighbourShapes(level, pos, 3);
        }
    }

    @Override
    public void playerWillDestroy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == Part.TOP) {
            BlockPos otherPos = pos.relative(getOtherBlockDirection(state));
            BlockState otherState = level.getBlockState(otherPos);
            if (otherState.is(this) && otherState.getValue(PART) == Part.BOTTOM) {
                level.setBlock(otherPos, Blocks.AIR.defaultBlockState(), 35);
                level.levelEvent(player, 2001, otherPos, Block.getId(otherState));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @NotNull BlockState updateShape(@NotNull BlockState state, @NotNull Direction direction,
                                           @NotNull BlockState neighborState, @NotNull LevelAccessor level,
                                           @NotNull BlockPos pos, @NotNull BlockPos neighborPos) {
        if (direction == getOtherBlockDirection(state)) {
            return neighborState.is(this) && neighborState.getValue(PART) != state.getValue(PART)
                    ? state
                    : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public boolean isPathfindable(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos,
                                  @NotNull PathComputationType type) {
        return false;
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
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    protected @NotNull Direction getOtherBlockDirection(@NotNull BlockState state) {
        return state.getValue(PART) == Part.BOTTOM ? state.getValue(FACING).getOpposite() : state.getValue(FACING);
    }

    public enum Part implements StringRepresentable {
        TOP("top"),
        BOTTOM("bottom");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public @NotNull String getSerializedName() {
            return this.name;
        }
    }
}
