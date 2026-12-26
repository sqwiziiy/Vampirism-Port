package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.items.IEntityCrossbowArrow;
import de.teamlapen.vampirism.api.items.IVampirismCrossbowArrow;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.items.CrossbowArrowItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;


public class CrossbowArrowEntity extends AbstractArrow implements IEntityCrossbowArrow {

    // 1.20.1 does not track AbstractArrow.inGround. A newly tracking client otherwise
    // starts flight at the impact point using the bolt's residual impact velocity.
    static final EntityDataAccessor<Boolean> EMBEDDED =
            SynchedEntityData.defineId(CrossbowArrowEntity.class, EntityDataSerializers.BOOLEAN);

    private @NotNull ItemStack arrowStack = new ItemStack(ModItems.CROSSBOW_ARROW_NORMAL);
    private boolean ignoreHurtTimer = false;

    public CrossbowArrowEntity(@NotNull EntityType<? extends CrossbowArrowEntity> type, @NotNull Level world) {
        super(type, world);
    }

    public CrossbowArrowEntity(Level level, LivingEntity entity, ItemStack stack) {
        super(ModEntities.CROSSBOW_ARROW, entity, level);
        this.arrowStack = stack.copy();
        this.arrowStack.setCount(1);
    }

    /**
     * @param arrow ItemStack of the represented arrow. Is copied.
     */
    public CrossbowArrowEntity(@NotNull Level worldIn, double x, double y, double z, @NotNull ItemStack arrow) {
        this(ModEntities.CROSSBOW_ARROW, worldIn);
        this.setPos(x, y, z);
        this.arrowStack = arrow.copy();
        arrowStack.setCount(1);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.put("arrowStack", arrowStack.save(new CompoundTag()));
    }

    public CrossbowArrowItem.EnumArrowType getArrowType() {
        return arrowStack.getItem() instanceof CrossbowArrowItem ? ((CrossbowArrowItem) arrowStack.getItem()).getType() : CrossbowArrowItem.EnumArrowType.NORMAL;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(EMBEDDED, false);
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(EMBEDDED) && level().isClientSide) {
            // In particular, resume flight when the real supporting block is removed.
            inGround = entityData.get(EMBEDDED);
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        // A predicted hit may never be confirmed (e.g. client saw an old block).
        // A real position correction supersedes it, but packet rounding alone does not.
        if (level().isClientSide && inGround && !entityData.get(EMBEDDED)
                && position().distanceToSqr(x, y, z) > 3.0 / (4096.0 * 4096.0)) {
            inGround = false;
        }
        super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
    }

    @Override
    public void tick() {
        if (level().isClientSide && entityData.get(EMBEDDED)) {
            // A client with a temporarily different collision shape must not replay
            // the impact on the next tick. Vanilla still decays the original shake.
            inGround = true;
        }
        super.tick();
        if (!level().isClientSide) {
            entityData.set(EMBEDDED, inGround && !isNoPhysics());
        }
    }

    public @NotNull RandomSource getRNG() {
        return this.random;
    }

    @Override
    public void setIgnoreHurtTimer() {
        this.ignoreHurtTimer = true;
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (!level().isClientSide) {
            entityData.set(EMBEDDED, inGround && !isNoPhysics());
        }
        if (compound.contains("arrowStack")) {
            ItemStack loaded = ItemStack.of(compound.getCompound("arrowStack"));
            if (!loaded.isEmpty()) {
                arrowStack = loaded;
            }
        }
    }

    @Override
    protected void doPostHurtEffects(@NotNull LivingEntity living) {
        super.doPostHurtEffects(living);
        Item item = arrowStack.getItem();
        if (item instanceof IVampirismCrossbowArrow) {
            if (ignoreHurtTimer && living.invulnerableTime > 0) {
                living.invulnerableTime = 0;
            }
            ((IVampirismCrossbowArrow<?>) item).onHitEntity(arrowStack, living, this, getOwner());
        }
    }

    @NotNull
    @Override
    protected ItemStack getPickupItem() {
        return arrowStack;
    }

    @Override
    protected void onHitBlock(@NotNull BlockHitResult blockRayTraceResult) {
        Item item = arrowStack.getItem();
        if (item instanceof IVampirismCrossbowArrow) {
            ((IVampirismCrossbowArrow<?>) item).onHitBlock(arrowStack, blockRayTraceResult.getBlockPos(), this, getOwner());
        }
        super.onHitBlock(blockRayTraceResult);
    }

    public void setEffectsFromItem(ItemStack stack) {
        // No-op: advanced tipped arrow effects deferred
    }
}
