package de.teamlapen.vampirism.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * Base class for Vampirism blocks that have a BlockEntity (container).
 *
 * <p>Ported from Forge {@code VampirismBlockContainer}.
 *
 * <p>Provides:
 * <ul>
 *   <li>{@link #onRemove} that calls {@link #clearContainer} before removing the block entity.</li>
 *   <li>{@link #dropInventoryTileEntityItems} helper to drop all items from the inventory.</li>
 * </ul>
 */
public abstract class VampirismBlockContainer extends BaseEntityBlock {

    public VampirismBlockContainer(Properties properties) {
        super(properties);
    }

    @Override
    public void onRemove(@NotNull BlockState state, @NotNull Level worldIn, @NotNull BlockPos pos,
                         @NotNull BlockState newState, boolean isMoving) {
        if (state.hasBlockEntity() && (state.is(newState.getBlock()) || !newState.hasBlockEntity())) {
            this.clearContainer(state, worldIn, pos);
            super.onRemove(state, worldIn, pos, newState, isMoving);
        }
    }

    /** Override to drop items when the block is removed. Default implementation is a no-op. */
    protected void clearContainer(@NotNull BlockState state, @NotNull Level worldIn, @NotNull BlockPos pos) {
    }

    /** Drops all items from the block entity's inventory (if it implements {@link Container}). */
    protected void dropInventoryTileEntityItems(@NotNull Level world, @NotNull BlockPos pos) {
        BlockEntity tileEntity = world.getBlockEntity(pos);
        if (!(tileEntity instanceof Container inventory)) {
            return;
        }
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (!item.isEmpty()) {
                net.minecraft.world.Containers.dropItemStack(world, pos.getX(), pos.getY(), pos.getZ(), item);
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
    }
}
