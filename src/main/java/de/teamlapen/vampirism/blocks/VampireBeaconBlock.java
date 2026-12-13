package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.blockentity.VampireBeaconBlockEntity;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModStats;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class VampireBeaconBlock extends VampirismBlockContainer implements BeaconBeamBlock {

    public VampireBeaconBlock(@NotNull Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull DyeColor getColor() {
        return DyeColor.RED;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new VampireBeaconBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state, @NotNull BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.VAMPIRE_BEACON, VampireBeaconBlockEntity::tick);
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull InteractionHand hand, @NotNull BlockHitResult hit) {
        if (!level.isClientSide) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.awardStat(ModStats.interact_with_ancient_beacon);
            }
            if (Helper.isHunter(player) && level.getBlockEntity(pos) instanceof VampireBeaconBlockEntity blockEntity) {
                // Phase 64X: Check if beacon has valid base before opening menu
                if (blockEntity.getLevels() > 0) {
                    player.openMenu(blockEntity);
                } else {
                    player.displayClientMessage(Component.translatable("container.vampirism.vampire_beacon.no_base"), true);
                }
                return InteractionResult.CONSUME;
            }
            player.displayClientMessage(Component.translatable("text.vampirism.unfamiliar"), true);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        if (stack.hasCustomHoverName() && level.getBlockEntity(pos) instanceof VampireBeaconBlockEntity blockEntity) {
            blockEntity.setCustomName(stack.getHoverName());
        }
    }
}
