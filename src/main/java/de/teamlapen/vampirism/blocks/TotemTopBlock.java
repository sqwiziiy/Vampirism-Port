package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.blockentity.TotemBlockEntity;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TotemTopBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 10, 13),
            Block.box(1, 1, 1, 15, 9, 15));

    private final @Nullable ResourceLocation factionId;
    private final boolean crafted;

    public TotemTopBlock(boolean crafted, @Nullable ResourceLocation factionId) {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .strength(12.0F, 2000.0F)
                .sound(SoundType.STONE)
                .pushReaction(PushReaction.BLOCK));
        this.crafted = crafted;
        this.factionId = factionId;
    }

    @Override
    public float getExplosionResistance() {
        return Float.MAX_VALUE;
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE;
    }

    @Override
    public float getDestroyProgress(@NotNull BlockState state, @NotNull Player player,
                                    @NotNull BlockGetter level, @NotNull BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof TotemBlockEntity totem
                && !totem.canPlayerRemoveBlock(player, false)) {
            return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new TotemBlockEntity(pos, state);
    }

    @Override
    public void neighborChanged(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                @NotNull Block block, @NotNull BlockPos fromPos, boolean isMoving) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TotemBlockEntity totem) {
            totem.updateTileStatus();
        }
    }

    @Override
    public void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                         @NotNull BlockState newState, boolean isMoving) {
        if (!(newState.getBlock() instanceof TotemTopBlock)) {
            if (level.getBlockEntity(pos) instanceof TotemBlockEntity totem) {
                totem.onRemovedNotDueToChunkUnload();
            }
            level.removeBlockEntity(pos);
        }
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                          @NotNull Player player, @NotNull InteractionHand hand,
                                          @NotNull BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockState(pos.below()).getBlock() == ModBlocks.TOTEM_BASE
                && level.getBlockEntity(pos) instanceof TotemBlockEntity totem) {
            totem.initiateCapture(player);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void playerWillDestroy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TotemBlockEntity totem
                && totem.getControllingFaction() != null) {
            if (!totem.canPlayerRemoveBlock(player)) {
                return;
            }
            totem.notifyNearbyPlayers(Component.translatable("text.vampirism.village.village_abandoned"));
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level,
                                                                           @NotNull BlockState state,
                                                                           @NotNull BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.TOTEM,
                level.isClientSide ? TotemBlockEntity::clientTick : TotemBlockEntity::serverTick);
    }

    public boolean isCrafted() {
        return crafted;
    }

    public @Nullable ResourceLocation getFactionId() {
        return factionId;
    }
}
