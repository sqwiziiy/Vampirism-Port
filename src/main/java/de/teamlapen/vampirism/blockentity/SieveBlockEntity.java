package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.blocks.SieveBlock;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.fluids.SieveFluidStorage;
import de.teamlapen.vampirism.fluids.VampirismFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.base.InsertionOnlyStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Blood Sieve BlockEntity for Fabric.
 */
public class SieveBlockEntity extends BlockEntity {

    private static final String TAG_FLUID_STORAGE = "fluid_storage";
    private static final long CAPACITY = VampirismFluidStorage.dropletsFromMb(2_000);
    private static final long TRANSFER_AMOUNT = VampirismFluidStorage.dropletsFromMb(2 * VReference.FOOD_TO_FLUID_BLOOD);

    public final SieveFluidStorage fluidStorage = new SieveFluidStorage(CAPACITY, this::setChangedAndSync);
    private final Storage<FluidVariant> externalFluidStorage = new InsertionOnlyStorage<>() {
        @Override
        public long insert(@NotNull FluidVariant resource, long maxAmount, @NotNull TransactionContext transaction) {
            return fluidStorage.insert(resource, maxAmount, transaction);
        }
    };
    private int cooldownPull = 0;
    private int cooldownProcess = 0;
    private boolean active;

    public SieveBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(de.teamlapen.vampirism.core.ModBlockEntities.SIEVE, pos, state);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @NotNull
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag nbt = new CompoundTag();
        nbt.putBoolean("active", isActive());
        CompoundTag fluidTag = new CompoundTag();
        fluidStorage.writeNbt(fluidTag);
        nbt.put(TAG_FLUID_STORAGE, fluidTag);
        return nbt;
    }

    public boolean isActive() {
        return active;
    }

    @Nullable
    public Storage<FluidVariant> getExternalFluidStorage(@Nullable Direction direction) {
        return direction == Direction.DOWN ? null : externalFluidStorage;
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        cooldownProcess = tag.getInt("cooldown_process");
        cooldownPull = tag.getInt("cooldown_pull");
        active = tag.getBoolean("active");
        if (tag.contains(TAG_FLUID_STORAGE)) {
            fluidStorage.readNbt(tag.getCompound(TAG_FLUID_STORAGE));
        }
    }

    public void onDataPacket(Connection net, @NotNull ClientboundBlockEntityDataPacket pkt) {
        boolean old = active;
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            active = tag.getBoolean("active");
            if (tag.contains(TAG_FLUID_STORAGE)) {
                fluidStorage.readNbt(tag.getCompound(TAG_FLUID_STORAGE));
            }
            if (active != old && level != null) {
                this.level.sendBlockUpdated(getBlockPos(), level.getBlockState(worldPosition), level.getBlockState(worldPosition), 3);
            }
        }
    }

    @Override
    public void saveAdditional(@NotNull CompoundTag compound) {
        super.saveAdditional(compound);
        compound.putInt("cooldown_process", this.cooldownProcess);
        compound.putInt("cooldown_pull", this.cooldownPull);
        compound.putBoolean("active", this.active);
        CompoundTag fluidTag = new CompoundTag();
        fluidStorage.writeNbt(fluidTag);
        compound.put(TAG_FLUID_STORAGE, fluidTag);
    }

    public static void tick(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull SieveBlockEntity blockEntity) {
        if (--blockEntity.cooldownProcess < 0) {
            blockEntity.cooldownProcess = 15;
            long moved = blockEntity.pushBloodToBelow(level, pos);
            if (moved > 0) {
                blockEntity.cooldownProcess = 30;
                blockEntity.setActive(true, state);
            } else if (blockEntity.fluidStorage.amount <= 0) {
                blockEntity.setActive(false, state);
            }
        }
        
        if (--blockEntity.cooldownPull < 0) {
            blockEntity.cooldownPull = 10;
            if (blockEntity.pullConvertibleFluidFromAbove(level, pos) > 0) {
                blockEntity.setActive(true, state);
            }
        }
    }

    private long pullConvertibleFluidFromAbove(@NotNull Level level, @NotNull BlockPos pos) {
        Storage<FluidVariant> source = FluidStorage.SIDED.find(level, pos.above(), Direction.DOWN);
        if (source == null) {
            return 0;
        }

        try (Transaction transaction = Transaction.openOuter()) {
            long moved = StorageUtil.move(source, fluidStorage, SieveFluidStorage::canConvertToBlood, TRANSFER_AMOUNT, transaction);
            if (moved > 0) {
                transaction.commit();
                return moved;
            }
        }
        return 0;
    }

    private long pushBloodToBelow(@NotNull Level level, @NotNull BlockPos pos) {
        Storage<FluidVariant> target = FluidStorage.SIDED.find(level, pos.below(), Direction.UP);
        if (target == null || fluidStorage.amount <= 0) {
            return 0;
        }

        try (Transaction transaction = Transaction.openOuter()) {
            long moved = StorageUtil.move(fluidStorage, target, variant -> !variant.isBlank(), TRANSFER_AMOUNT, transaction);
            if (moved > 0) {
                transaction.commit();
                return moved;
            }
        }
        return 0;
    }

    private void setActive(boolean active, @NotNull BlockState blockState) {
        if (this.active != active) {
            this.active = active;
            if (this.level != null && blockState.getBlock() == ModBlocks.BLOOD_SIEVE) {
                this.level.setBlockAndUpdate(getBlockPos(), blockState.setValue(SieveBlock.PROPERTY_ACTIVE, active));
            }
            setChanged();
        }
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }
}
