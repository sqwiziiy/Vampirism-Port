package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.blockentity.MotherBlockEntity;
import de.teamlapen.vampirism.blockentity.VulnerableRemainsBlockEntity;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public class RemainsDefenderEntity extends Mob implements IRemainsEntity {

    private static final EntityDataAccessor<Direction> DATA_ATTACH_FACE_ID =
            SynchedEntityData.defineId(RemainsDefenderEntity.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Integer> DATA_LIGHT_TICKS_REMAINING =
            SynchedEntityData.defineId(RemainsDefenderEntity.class, EntityDataSerializers.INT);

    public RemainsDefenderEntity(EntityType<? extends RemainsDefenderEntity> type, Level level) {
        super(type, level);
        this.xpReward = 5;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.ARMOR, 15.0D)
                .add(Attributes.ATTACK_DAMAGE, 10.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 10.0F, 0.5F, false));
        goalSelector.addGoal(2, new RemainsDefenderAttackGoal());
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new RemainsDefenderAttackTargetGoal(this));
    }

    @Override
    protected @NotNull MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    public @NotNull SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().getGameTime() % 512L == 32L && getVehicle() == null
                && !level().getBlockState(blockPosition().relative(getAttachFace())).is(ModTags.Blocks.ACTIVE_REMAINS)) {
            discard();
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        int lightTicks = getLightTicksRemaining();
        if (lightTicks > 0) {
            setLightTicksRemaining(lightTicks - 1);
        }
    }

    @Override
    public boolean isInvulnerableTo(@NotNull DamageSource source) {
        return source.is(ModTags.DamageTypes.MOTHER_RESISTANT_TO)
                || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.DROWN)
                || super.isInvulnerableTo(source);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.REMAINS_DEFENDER_AMBIENT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.REMAINS_DEFENDER_DEATH;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(@NotNull DamageSource source) {
        return ModSounds.REMAINS_DEFENDER_HIT;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ATTACH_FACE_ID, Direction.DOWN);
        entityData.define(DATA_LIGHT_TICKS_REMAINING, 0);
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int face = tag.getByte("AttachFace");
        setAttachFace(face >= 0 && face < Direction.values().length ? Direction.from3DDataValue(face) : Direction.DOWN);
        setLightTicksRemaining(tag.getInt("LightTicks"));
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("AttachFace", (byte) getAttachFace().get3DDataValue());
        tag.putInt("LightTicks", getLightTicksRemaining());
    }

    @Override
    protected boolean canRide(@NotNull Entity vehicle) {
        return vehicle instanceof VulnerableRemainsDummyEntity;
    }

    @Override
    public void rideTick() {
        tick();
    }

    @Override
    public void move(@NotNull MoverType type, @NotNull Vec3 movement) {
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (super.hurt(source, amount)) {
            getDummy().ifPresent(dummy -> dummy.childrenIsHurt(source, isDeadOrDying(), getAttachFace()));
            return true;
        }
        return false;
    }

    @Override
    protected void actuallyHurt(@NotNull DamageSource source, float amount) {
        super.actuallyHurt(source, amount);
        invulnerableTime *= 2;
    }

    @Override
    public @NotNull Vec3 getDeltaMovement() {
        return Vec3.ZERO;
    }

    @Override
    public void setDeltaMovement(@NotNull Vec3 movement) {
    }

    public void setAttachFace(Direction face) {
        entityData.set(DATA_ATTACH_FACE_ID, face);
    }

    public Direction getAttachFace() {
        return entityData.get(DATA_ATTACH_FACE_ID);
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> key) {
        if (DATA_ATTACH_FACE_ID.equals(key)) {
            setBoundingBox(makeBoundingBox());
            refreshDimensions();
        }
        super.onSyncedDataUpdated(key);
    }

    @Override
    public boolean canBeCollidedWith() {
        return isAlive();
    }

    @Override
    protected float getStandingEyeHeight(@NotNull Pose pose, @NotNull EntityDimensions dimensions) {
        return switch (getAttachFace()) {
            case UP -> 0.8F;
            case DOWN -> 0.2F;
            default -> 0.5F;
        };
    }

    @Override
    public void push(@NotNull Entity entity) {
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        if (super.startRiding(vehicle, force)) {
            reapplyPosition();
            return true;
        }
        return false;
    }

    @Override
    protected @NotNull AABB makeBoundingBox() {
        Direction attachFace = getAttachFace().getOpposite();
        AABB box = new AABB(BlockPos.ZERO);
        return (switch (attachFace.getAxis()) {
            case X -> box.contract(0, 4D / 16D, 4D / 16D).contract(0, -4D / 16D, -4D / 16D);
            case Y -> box.contract(4D / 16D, 0, 4D / 16D).contract(-4D / 16D, 0, -4D / 16D);
            case Z -> box.contract(4D / 16D, 4D / 16D, 0).contract(-4D / 16D, -4D / 16D, 0);
        }).contract(attachFace.getStepX() * 12D / 16D, attachFace.getStepY() * 12D / 16D,
                attachFace.getStepZ() * 12D / 16D).move(blockPosition());
    }

    @Override
    protected void reapplyPosition() {
        if (getVehicle() != null) {
            Direction attachFace = getAttachFace();
            setPos(Vec3.atBottomCenterOf(getVehicle().blockPosition().above())
                    .subtract(attachFace.getStepX(), attachFace.getStepY(), attachFace.getStepZ()));
        } else {
            super.reapplyPosition();
        }
    }

    @Override
    public @Nullable BlockPos getOwnerLocation() {
        return getDummy().map(VulnerableRemainsDummyEntity::getOwnerLocation).orElse(null);
    }

    public java.util.Optional<VulnerableRemainsDummyEntity> getDummy() {
        return java.util.Optional.ofNullable(getVehicle())
                .filter(VulnerableRemainsDummyEntity.class::isInstance)
                .map(VulnerableRemainsDummyEntity.class::cast);
    }

    private void setLightTicksRemaining(int ticks) {
        entityData.set(DATA_LIGHT_TICKS_REMAINING, ticks);
    }

    public int getLightTicksRemaining() {
        return entityData.get(DATA_LIGHT_TICKS_REMAINING);
    }

    private class RemainsDefenderAttackGoal extends Goal {
        private int attackTime;

        RemainsDefenderAttackGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && level().getDifficulty() != Difficulty.PEACEFUL;
        }

        @Override
        public void start() {
            attackTime = 40;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (level().getDifficulty() == Difficulty.PEACEFUL) {
                return;
            }
            --attackTime;
            LivingEntity target = getTarget();
            if (target == null) {
                return;
            }
            getLookControl().setLookAt(target, 180.0F, 180.0F);
            if (distanceToSqr(target) < 400D) {
                if (attackTime <= 0) {
                    attackTime = 20 + random.nextInt(10) * 20 / 2;
                    Vec3 position = position();
                    Vec3 direction = getViewVector(1.0F);
                    DarkBloodProjectileEntity projectile = new DarkBloodProjectileEntity(level(), position.x, position.y,
                            position.z, direction.x, direction.y, direction.z);
                    projectile.setOwner(RemainsDefenderEntity.this);
                    projectile.setDamage((float) getAttributeValue(Attributes.ATTACK_DAMAGE), 0);
                    projectile.excludeShooter();
                    level().addFreshEntity(projectile);
                    setLightTicksRemaining(40);
                }
            } else {
                setTarget(null);
            }
            super.tick();
        }
    }

    private static class RemainsDefenderAttackTargetGoal extends NearestAttackableTargetGoal<LivingEntity> {
        RemainsDefenderAttackTargetGoal(RemainsDefenderEntity entity) {
            super(entity, LivingEntity.class, 10, true, false, target -> {
                if (target instanceof ServerPlayer player && entity.level() instanceof ServerLevel serverLevel
                        && entity.getDummy().flatMap(VulnerableRemainsDummyEntity::getOwnerBlockEntity)
                        .flatMap(blockEntity -> blockEntity.getMother(serverLevel))
                        .map(MotherBlockEntity::involvedPlayerIds)
                        .map(players -> players.stream().anyMatch(uuid -> uuid.equals(player.getUUID())))
                        .orElse(false)) {
                    return true;
                }
                return !(target instanceof IRemainsEntity) && !Helper.isVampire(target);
            });
        }
    }
}
