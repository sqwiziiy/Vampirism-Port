package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Forge-parity soul pickup entity, similar to an XP orb.
 */
public class SoulOrbEntity extends Entity implements ItemSupplier {

    public static final EntityDataAccessor<String> TYPE_PARAMETER = SynchedEntityData.defineId(SoulOrbEntity.class, EntityDataSerializers.STRING);

    private int delayBeforePickup;
    private @Nullable Player player;
    private int age;
    private @Nullable ItemStack soulItemStack;

    public SoulOrbEntity(@NotNull Level level, double x, double y, double z, @NotNull Variant variant) {
        super(ModEntities.SOUL_ORB, level);
        this.setVariant(variant);
        this.delayBeforePickup = 10;
        this.setPos(x, y, z);
        this.setYRot((float) (Math.random() * 360.0D));
        this.setDeltaMovement(
                (this.random.nextDouble() * 0.2F - 0.1F) * 2.0D,
                this.random.nextDouble() * 0.2D * 2.0D,
                (this.random.nextDouble() * 0.2F - 0.1F) * 2.0D);
    }

    public SoulOrbEntity(@NotNull EntityType<? extends SoulOrbEntity> type, @NotNull Level level) {
        super(type, level);
    }

    @Override
    public @NotNull Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    public @NotNull Variant getVariant() {
        try {
            return Variant.valueOf(this.entityData.get(TYPE_PARAMETER));
        } catch (IllegalArgumentException ignored) {
            return Variant.NONE;
        }
    }

    private void setVariant(@NotNull Variant variant) {
        this.entityData.set(TYPE_PARAMETER, variant.name());
        this.soulItemStack = null;
    }

    @Override
    public @NotNull ItemStack getItem() {
        return getSoulItemStack();
    }

    public @NotNull ItemStack getSoulItemStack() {
        if (this.soulItemStack == null) {
            this.soulItemStack = createSoulItemStack();
        }
        return this.soulItemStack;
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isInvisibleTo(@NotNull Player player) {
        if (getVariant() == Variant.VAMPIRE) {
            return !Helper.isHunter(player) || player.isSpectator();
        }
        return true;
    }

    @Override
    public void playerTouch(@NotNull Player player) {
        if (!this.level().isClientSide && this.delayBeforePickup == 0 && Helper.isHunter(player)) {
            if (player.getInventory().add(getSoulItemStack())) {
                player.take(this, 1);
                this.discard();
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.delayBeforePickup > 0) {
            this.delayBeforePickup--;
        }

        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        if (this.isEyeInFluid(FluidTags.WATER)) {
            Vec3 movement = this.getDeltaMovement();
            this.setDeltaMovement(movement.x * 0.99F, Math.min(movement.y + 5.0E-4F, 0.06F), movement.z * 0.99F);
        } else if (!this.isNoGravity()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0D, -0.03D, 0.0D));
        }

        if (this.level().getFluidState(blockPosition()).is(FluidTags.LAVA)) {
            this.setDeltaMovement((this.random.nextFloat() - this.random.nextFloat()) * 0.2F, 0.2F, (this.random.nextFloat() - this.random.nextFloat()) * 0.2F);
            this.playSound(SoundEvents.GENERIC_BURN, 0.4F, 2.0F + this.random.nextFloat() * 0.4F);
        }
        if (!this.level().noCollision(this.getBoundingBox())) {
            this.moveTowardsClosestSpace(this.getX(), (this.getBoundingBox().minY + this.getBoundingBox().maxY) / 2.0D, this.getZ());
        }

        if (this.age % 10 == 5 && (this.player == null || !this.player.isAlive() || this.player.distanceToSqr(this) > 64)) {
            this.player = this.level().getNearestPlayer(this.getX(), this.getY(), this.getZ(), 8, EntitySelector.NO_SPECTATORS.and(Helper::isHunter));
        }

        if (this.player != null) {
            Vec3 direction = new Vec3(
                    this.player.getX() - this.getX(),
                    this.player.getY() + this.player.getEyeHeight() / 2.0D - this.getY(),
                    this.player.getZ() - this.getZ());
            double distanceSq = direction.lengthSqr();
            if (distanceSq < 64.0D) {
                double strength = 1.0D - Math.sqrt(distanceSq) / 8.0D;
                this.setDeltaMovement(this.getDeltaMovement().add(direction.normalize().scale(strength * strength * 0.1D)));
            }
        }

        this.move(MoverType.SELF, this.getDeltaMovement());
        float friction = 0.98F;

        if (this.onGround()) {
            BlockPos underPos = new BlockPos(Mth.floor(this.getX()), Mth.floor(this.getBoundingBox().minY) - 1, Mth.floor(this.getZ()));
            BlockState underState = this.level().getBlockState(underPos);
            friction = underState.getBlock().getFriction() * 0.98F;
        }

        this.setDeltaMovement(this.getDeltaMovement().multiply(friction, 0.9800000190734863D, friction));

        if (this.onGround()) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(1D, -0.8999999761581421D, 1D));
        }

        this.age++;

        if (this.age >= 6000) {
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag compound) {
        compound.putString("type", this.getVariant().name());
        compound.putInt("age", this.age);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(TYPE_PARAMETER, Variant.NONE.name());
    }

    @Override
    protected @NotNull MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag compound) {
        try {
            this.setVariant(Variant.valueOf(compound.getString("type")));
        } catch (IllegalArgumentException ignored) {
            this.setVariant(Variant.NONE);
        }
        this.age = compound.getInt("age");
        this.soulItemStack = null;
    }

    private @NotNull ItemStack createSoulItemStack() {
        return new ItemStack(ModItems.SOUL_ORB_VAMPIRE);
    }

    public enum Variant {
        NONE,
        VAMPIRE
    }
}
