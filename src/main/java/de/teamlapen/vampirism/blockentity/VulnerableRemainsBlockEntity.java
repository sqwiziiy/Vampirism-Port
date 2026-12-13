package de.teamlapen.vampirism.blockentity;

import de.teamlapen.vampirism.blocks.mother.MotherTreeStructure;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.IRemainsEntity;
import de.teamlapen.vampirism.entity.VulnerableRemainsDummyEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class VulnerableRemainsBlockEntity extends BlockEntity {

    public static final int MAX_HEALTH = 100;

    private static final String HEALTH_KEY = "health";
    private static final String LAST_DAMAGE_KEY = "lastDamage";
    private static final String MOTHER_POS_KEY = "motherPos";
    private static final String DUMMY_UUID_KEY = "dummy_entity_id";

    private int health = MAX_HEALTH;
    private long lastDamage;
    private @Nullable BlockPos motherPos;
    private @Nullable UUID dummyEntityId;
    private boolean firstServerTick = true;
    private boolean spawnedBackup;

    public VulnerableRemainsBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        super(ModBlockEntities.VULNERABLE_REMAINS, pos, state);
    }

    public static void serverTick(@NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull BlockState state,
                                  @NotNull VulnerableRemainsBlockEntity blockEntity) {
        if (blockEntity.firstServerTick) {
            blockEntity.firstServerTick = false;
            blockEntity.resolveMotherReference(level);
            blockEntity.ensureDummy(level);
            blockEntity.getMother(level).ifPresent(MotherBlockEntity::updateFightStatus);
            return;
        }

        if (level.getGameTime() % 20L == 0L) {
            blockEntity.resolveMotherReference(level);
            blockEntity.ensureDummy(level);
        }

        if (level.getGameTime() % 128L == 3L
                && level.getGameTime() - blockEntity.lastDamage > 3 * 60 * 20L
                && blockEntity.health < MAX_HEALTH) {
            blockEntity.health = Math.min(blockEntity.health + 10, MAX_HEALTH);
            if (blockEntity.health == MAX_HEALTH) {
                blockEntity.spawnedBackup = false;
            }
            blockEntity.setChanged();
            blockEntity.sync();
        }
    }

    public int getHealth() {
        return health;
    }

    public void onDamageDealt(@NotNull DamageSource source, float damageAmount) {
        if (level == null || level.isClientSide || damageAmount <= 0.0F || getBlockState().getBlock() != ModBlocks.ACTIVE_VULNERABLE_REMAINS) {
            return;
        }

        health = Math.max(0, health - Math.max(1, (int) damageAmount));
        lastDamage = level.getGameTime();
        setChanged();

        boolean destroyed = health <= 0;
        if (destroyed) {
            destroyVulnerability();
        } else {
            sync();
        }

        getMother((ServerLevel) level).ifPresent(mother -> {
            if (source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker) {
                mother.onVulnerabilityHit(attacker, destroyed);
            } else if (destroyed) {
                mother.notifyObjectiveDestroyed();
            }
        });

        if (!spawnedBackup && health <= MAX_HEALTH / 2 && level instanceof ServerLevel serverLevel) {
            ensureDummy(serverLevel).spawnDefenders();
            spawnedBackup = true;
        }
    }

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        health = tag.contains(HEALTH_KEY, Tag.TAG_ANY_NUMERIC) ? tag.getInt(HEALTH_KEY) : MAX_HEALTH;
        lastDamage = tag.getLong(LAST_DAMAGE_KEY);
        if (tag.contains(MOTHER_POS_KEY, Tag.TAG_INT_ARRAY)) {
            int[] pos = tag.getIntArray(MOTHER_POS_KEY);
            if (pos.length == 3) {
                motherPos = new BlockPos(pos[0], pos[1], pos[2]);
            }
        } else {
            motherPos = null;
        }
        if (tag.contains(DUMMY_UUID_KEY, Tag.TAG_INT_ARRAY)) {
            dummyEntityId = tag.getUUID(DUMMY_UUID_KEY);
        } else {
            dummyEntityId = null;
        }
        firstServerTick = true;
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(HEALTH_KEY, health);
        tag.putLong(LAST_DAMAGE_KEY, lastDamage);
        if (motherPos != null) {
            tag.putIntArray(MOTHER_POS_KEY, new int[]{motherPos.getX(), motherPos.getY(), motherPos.getZ()});
        }
        if (dummyEntityId != null) {
            tag.putUUID(DUMMY_UUID_KEY, dummyEntityId);
        }
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel serverLevel) {
            cleanupOwnedDummy(serverLevel);
        }
    }

    private void destroyVulnerability() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState currentState = getBlockState();
        level.setBlockAndUpdate(worldPosition, ModBlocks.INCAPACITATED_VULNERABLE_REMAINS.defaultBlockState());
        cleanupOwnedDummy(serverLevel);
        if (currentState != getBlockState()) {
            setChanged();
        }
    }

    private void resolveMotherReference(ServerLevel level) {
        if (motherPos != null && level.hasChunkAt(motherPos) && level.getBlockEntity(motherPos) instanceof MotherBlockEntity) {
            return;
        }
        motherPos = MotherTreeStructure.findMother(level, worldPosition).map(pair -> pair.getLeft().immutable()).orElse(null);
        setChanged();
    }

    public Optional<MotherBlockEntity> getMother(ServerLevel level) {
        if (motherPos != null && level.hasChunkAt(motherPos) && level.getBlockEntity(motherPos) instanceof MotherBlockEntity motherBlockEntity) {
            return Optional.of(motherBlockEntity);
        }
        return Optional.empty();
    }

    private VulnerableRemainsDummyEntity ensureDummy(ServerLevel level) {
        if (dummyEntityId != null) {
            Entity entity = level.getEntity(dummyEntityId);
            if (entity instanceof VulnerableRemainsDummyEntity dummy && dummy.isOwnedBy(worldPosition)) {
                return dummy;
            }
            dummyEntityId = null;
            setChanged();
        }

        List<VulnerableRemainsDummyEntity> existing = level.getEntitiesOfClass(
                VulnerableRemainsDummyEntity.class,
                new AABB(worldPosition).inflate(1.5D),
                dummy -> dummy.isOwnedBy(worldPosition)
        );
        if (!existing.isEmpty()) {
            existing.sort(Comparator.comparing(Entity::getUUID));
            VulnerableRemainsDummyEntity primary = existing.get(0);
            for (int i = 1; i < existing.size(); i++) {
                existing.get(i).discard();
            }
            dummyEntityId = primary.getUUID();
            setChanged();
            return primary;
        }

        VulnerableRemainsDummyEntity entity = ModEntities.VULNERABLE_REMAINS_DUMMY.create(level);
        if (entity == null) {
            throw new IllegalStateException("Failed to create vulnerable_remains_dummy");
        }

        entity.setOwnerLocation(worldPosition);
        Vec3 spawnPos = Vec3.atCenterOf(worldPosition).add(0.0D, -0.51D, 0.0D);
        entity.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        level.addFreshEntity(entity);
        dummyEntityId = entity.getUUID();
        sync();
        return entity;
    }

    public void onPlaced() {
        if (level instanceof ServerLevel serverLevel) {
            ensureDummy(serverLevel).spawnDefenders();
        }
    }

    public void checkNeighbor(BlockPos neighborPos) {
        if (level instanceof ServerLevel serverLevel && serverLevel.getBlockState(neighborPos).isAir()) {
            Direction direction = directionBetween(worldPosition, neighborPos);
            if (direction != null) {
                ensureDummy(serverLevel).spawnDefender(direction);
            }
        }
    }

    @Nullable
    private static Direction directionBetween(BlockPos origin, BlockPos neighbor) {
        int dx = neighbor.getX() - origin.getX();
        int dy = neighbor.getY() - origin.getY();
        int dz = neighbor.getZ() - origin.getZ();
        for (Direction direction : Direction.values()) {
            if (direction.getStepX() == dx && direction.getStepY() == dy && direction.getStepZ() == dz) {
                return direction;
            }
        }
        return null;
    }

    private void cleanupOwnedDummy(ServerLevel level) {
        if (dummyEntityId == null) {
            return;
        }
        Entity entity = level.getEntity(dummyEntityId);
        if (entity instanceof IRemainsEntity remainsEntity && remainsEntity.isOwnedBy(worldPosition)) {
            entity.getPassengers().forEach(passenger -> passenger.discard());
            entity.discard();
        }
        dummyEntityId = null;
        setChanged();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            BlockState blockState = getBlockState();
            level.sendBlockUpdated(worldPosition, blockState, blockState, 3);
        }
    }
}
