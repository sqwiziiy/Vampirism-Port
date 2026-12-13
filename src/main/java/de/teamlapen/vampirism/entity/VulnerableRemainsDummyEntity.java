package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.blockentity.VulnerableRemainsBlockEntity;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.core.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.EnumMap;
import java.util.Optional;

public class VulnerableRemainsDummyEntity extends LivingEntity implements IRemainsEntity {

    private static final String OWNER_POS_KEY = "ownerPos";

    private @Nullable BlockPos ownerPos;
    private final Map<Direction, Integer> defenderRespawnDelay = new EnumMap<>(Direction.class);

    public VulnerableRemainsDummyEntity(EntityType<? extends VulnerableRemainsDummyEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.@NotNull Builder createAttributes() {
        return LivingEntity.createLivingAttributes();
    }

    @Override
    public @NotNull Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (isInvulnerableTo(source) || amount <= 0.0F || !(level() instanceof net.minecraft.server.level.ServerLevel)) {
            return false;
        }

        Optional<VulnerableRemainsBlockEntity> tile = getOwnerBlockEntity();
        if (tile.isEmpty()) {
            discard();
            return false;
        }

        tile.get().onDamageDealt(source, amount);
        // This entity delegates its health to the remains block entity, so it cannot
        // use LivingEntity.hurt's normal entity-event dispatch. Mirror the vanilla
        // hurt/death status event selected from the authoritative remains health.
        level().broadcastEntityEvent(this, (byte) (tile.get().getHealth() <= 0 ? 3 : 2));
        if (source.getEntity() instanceof LivingEntity attacker) {
            attacker.hurt(damageSources().thorns(this), 3.0F);
        }
        return true;
    }

    @Override
    public boolean isInvulnerableTo(@NotNull DamageSource source) {
        return isRemoved() || source.is(ModTags.DamageTypes.MOTHER_RESISTANT_TO) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean canBeCollidedWith() {
        return isAlive();
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public @NotNull Vec3 getDeltaMovement() {
        return Vec3.ZERO;
    }

    @Override
    public void setDeltaMovement(@NotNull Vec3 deltaMovement) {
    }

    @Override
    public void push(@NotNull Entity entity) {
    }

    @Override
    public void tick() {
        this.noPhysics = true;
        super.tick();
        this.noPhysics = false;
        if (ownerPos == null) {
            if (!level().isClientSide) {
                discard();
            }
            return;
        }
        Vec3 center = Vec3.atCenterOf(ownerPos).add(0.0D, -0.51D, 0.0D);
        setPos(center.x, center.y, center.z);
        if (!level().isClientSide && level().hasChunkAt(ownerPos)) {
            BlockState blockState = level().getBlockState(ownerPos);
            BlockEntity blockEntity = level().getBlockEntity(ownerPos);
            if (!blockState.is(ModBlocks.ACTIVE_VULNERABLE_REMAINS) || !(blockEntity instanceof VulnerableRemainsBlockEntity)) {
                getPassengers().forEach(passenger -> passenger.discard());
                discard();
            } else {
                defenderRespawnDelay.replaceAll((direction, delay) -> Math.max(0, delay - 1));
                if (level().getGameTime() % 400L == 16L) {
                    spawnDefender();
                }
            }
        }
    }

    @Override
    public @Nullable BlockPos getOwnerLocation() {
        return ownerPos;
    }

    public void setOwnerLocation(BlockPos ownerPos) {
        this.ownerPos = ownerPos.immutable();
    }

    public void childrenIsHurt(@NotNull DamageSource source, boolean killed, Direction direction) {
        getOwnerBlockEntity().ifPresent(blockEntity -> blockEntity.onDamageDealt(source, 0.0F));
        if (killed) {
            defenderRespawnDelay.put(direction, 100);
        }
    }

    public void spawnDefenders() {
        defenderRespawnDelay.clear();
        BlockPos pos = ownerPos;
        if (pos == null) {
            return;
        }
        Arrays.stream(Direction.values())
                .filter(direction -> level().getBlockState(pos.relative(direction)).canBeReplaced())
                .filter(direction -> !hasDefender(direction))
                .forEach(this::spawnDefender);
    }

    public void spawnDefender() {
        List<Direction> eligible = Arrays.stream(Direction.values())
                .filter(direction -> defenderRespawnDelay.getOrDefault(direction, 0) <= 0)
                .filter(direction -> ownerPos != null && level().getBlockState(ownerPos.relative(direction)).canBeReplaced())
                .filter(direction -> !hasDefender(direction))
                .toList();
        if (!eligible.isEmpty()) {
            spawnDefender(eligible.get(random.nextInt(eligible.size())));
        }
    }

    public void spawnDefender(Direction direction) {
        if (ownerPos == null || hasDefender(direction) || getPassengers().size() >= 6
                || defenderRespawnDelay.getOrDefault(direction, 0) > 0
                || !level().getBlockState(ownerPos.relative(direction)).canBeReplaced()) {
            return;
        }
        RemainsDefenderEntity defender = ModEntities.REMAINS_DEFENDER.create(level());
        if (defender == null) {
            return;
        }
        BlockPos adjacent = ownerPos.relative(direction);
        defender.setPos(Vec3.atBottomCenterOf(adjacent));
        defender.setAttachFace(direction.getOpposite());
        level().addFreshEntity(defender);
        defender.startRiding(this, true);
        defender.setYRot(0.0F);
        defender.yHeadRot = getYRot();
        defender.setOldPosAndRot();
    }

    private boolean hasDefender(Direction direction) {
        return getPassengers().stream().anyMatch(passenger -> passenger instanceof RemainsDefenderEntity defender
                && defender.getAttachFace().getOpposite() == direction);
    }

    @Override
    public @NotNull Iterable<ItemStack> getArmorSlots() {
        return Collections.emptyList();
    }

    @Override
    public @NotNull ItemStack getItemBySlot(@NotNull EquipmentSlot slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(@NotNull EquipmentSlot slot, @NotNull ItemStack stack) {
    }

    @Override
    public @NotNull HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        if (ownerPos != null) {
            tag.putIntArray(OWNER_POS_KEY, new int[]{ownerPos.getX(), ownerPos.getY(), ownerPos.getZ()});
        }
    }

    @Override
    protected boolean canAddPassenger(@NotNull Entity passenger) {
        return passenger instanceof RemainsDefenderEntity && getPassengers().size() < 6;
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        int[] pos = tag.getIntArray(OWNER_POS_KEY);
        if (pos.length == 3) {
            ownerPos = new BlockPos(pos[0], pos[1], pos[2]);
        } else {
            ownerPos = null;
        }
    }

    @Override
    public float getHealth() {
        return getOwnerBlockEntity().map(blockEntity -> (float) blockEntity.getHealth()).orElse(1.0F);
    }

    @Override
    public void setHealth(float health) {
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(@NotNull DamageSource source) {
        return ModSounds.REMAINS_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.REMAINS_DEATH;
    }

    @Override
    public net.minecraft.sounds.SoundSource getSoundSource() {
        return net.minecraft.sounds.SoundSource.HOSTILE;
    }

    public Optional<VulnerableRemainsBlockEntity> getOwnerBlockEntity() {
        if (ownerPos != null && level().hasChunkAt(ownerPos) && level().getBlockEntity(ownerPos) instanceof VulnerableRemainsBlockEntity blockEntity) {
            return Optional.of(blockEntity);
        }
        return Optional.empty();
    }
}
