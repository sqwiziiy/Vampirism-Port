package de.teamlapen.vampirism.blocks;

import de.teamlapen.vampirism.blockentity.PedestalBlockEntity;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.items.VampirismVampireSwordItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Blood pedestal. Holds one item and charges {@link de.teamlapen.vampirism.api.items.IBloodChargeable}
 * stacks from adjacent blood containers.
 */
public class PedestalBlock extends VampirismBlockContainer {

    private static final VoxelShape PEDESTAL_SHAPE = makeShape();

    public PedestalBlock() {
        super(Properties.of().strength(3F).noOcclusion());
    }

    private static @NotNull VoxelShape makeShape() {
        VoxelShape a = Block.box(1, 0, 1, 15, 1, 15);
        VoxelShape b = Block.box(2, 1, 2, 14, 2, 14);
        VoxelShape c = Block.box(5, 2, 5, 11, 3, 11);
        VoxelShape d = Block.box(6, 3, 6, 10, 7, 10);
        VoxelShape e = Block.box(5, 7, 5, 11, 8, 11);
        VoxelShape f = Block.box(3, 8, 3, 13, 9, 13);
        VoxelShape g1 = Block.box(4, 9, 4, 5, 11, 5);
        VoxelShape g2 = Block.box(11, 9, 4, 12, 11, 5);
        VoxelShape g3 = Block.box(4, 9, 11, 5, 11, 12);
        VoxelShape g4 = Block.box(11, 9, 11, 12, 11, 12);
        return Shapes.or(a, b, c, d, e, f, g1, g2, g3, g4);
    }

    private static void takeItemPlayer(@NotNull Player player, @NotNull InteractionHand hand, @NotNull ItemStack stack) {
        player.setItemInHand(hand, stack);
        if (stack.getItem() instanceof VampirismVampireSwordItem sword && sword.isFullyCharged(stack)) {
            sword.tryName(stack, player);
        }
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new PedestalBlockEntity(pos, state);
    }

    @Override
    public @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                        @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return PEDESTAL_SHAPE;
    }

    @Override
    public @NotNull InteractionResult use(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                          @NotNull Player player, @NotNull InteractionHand hand,
                                          @NotNull BlockHitResult hit) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof PedestalBlockEntity pedestal)) {
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            if (pedestal.hasStack()) {
                takeItemPlayer(player, hand, pedestal.removeStack());
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }

        ItemStack old = pedestal.hasStack() ? pedestal.removeStack() : ItemStack.EMPTY;
        ItemStack insert = held.copy();
        if (pedestal.setStack(insert)) {
            takeItemPlayer(player, hand, old);
            return InteractionResult.SUCCESS;
        }
        if (!old.isEmpty()) {
            pedestal.setStack(old);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void clearContainer(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof PedestalBlockEntity pedestal && pedestal.hasStack()) {
            popResource(level, pos, pedestal.removeStack());
        }
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState state,
                                                                  @NotNull BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.BLOOD_PEDESTAL,
                level.isClientSide ? PedestalBlockEntity::clientTick : PedestalBlockEntity::serverTick);
    }

    @Override
    public boolean hasAnalogOutputSignal(@NotNull BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity instanceof PedestalBlockEntity pedestal ? pedestal.getChargedProgress() : 0;
    }
}
