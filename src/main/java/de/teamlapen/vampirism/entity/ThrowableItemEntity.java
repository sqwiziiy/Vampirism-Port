package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.core.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;

/**
 * Generic thrown Vampirism item projectile.
 *
 * <p>Ported for holy-water splash bottles. The represented item must implement
 * {@link IVampirismThrowableItem}; impact behavior remains owned by the item.
 */
public class ThrowableItemEntity extends ThrowableProjectile implements ItemSupplier {

    private static final EntityDataAccessor<ItemStack> ITEM =
            SynchedEntityData.defineId(ThrowableItemEntity.class, EntityDataSerializers.ITEM_STACK);

    public ThrowableItemEntity(@NotNull EntityType<? extends ThrowableItemEntity> type, @NotNull Level level) {
        super(type, level);
    }

    public ThrowableItemEntity(@NotNull Level level, @NotNull LivingEntity thrower) {
        super(ModEntities.THROWABLE_ITEM, thrower, level);
    }

    @Override
    protected void defineSynchedData() {
        this.getEntityData().define(ITEM, ItemStack.EMPTY);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        ItemStack stack = getItem();
        if (!stack.isEmpty()) {
            compound.put("thrownItem", stack.save(new CompoundTag()));
        }
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        ItemStack stack = ItemStack.of(compound.getCompound("thrownItem"));
        if (stack.isEmpty()) {
            this.discard();
        } else {
            this.setItem(stack);
        }
    }

    @Override
    public @NotNull Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    @Override
    protected float getGravity() {
        return 0.05F;
    }

    @Override
    public @NotNull ItemStack getItem() {
        return this.getEntityData().get(ITEM);
    }

    public void setItem(@NotNull ItemStack stack) {
        if (!stack.isEmpty() && !(stack.getItem() instanceof IVampirismThrowableItem)) {
            throw new IllegalArgumentException("ThrowableItemEntity only accepts IVampirismThrowableItem, got " + stack);
        }
        this.getEntityData().set(ITEM, stack);
    }

    @Override
    protected void onHit(@NotNull HitResult result) {
        ItemStack stack = getItem();
        if (!stack.isEmpty()) {
            Item item = stack.getItem();
            if (item instanceof IVampirismThrowableItem throwableItem) {
                throwableItem.onImpact(this, stack, result, this.level().isClientSide);
            } else {
                VampirismModFabric.LOGGER.warn("Saved thrown item ({}) is not an IVampirismThrowableItem", stack);
            }
        }
        if (!this.level().isClientSide) {
            this.discard();
        }
    }

    public interface IVampirismThrowableItem {
        void onImpact(ThrowableItemEntity entity, ItemStack stack, HitResult impact, boolean remote);
    }
}
