package de.teamlapen.vampirism.sit;

import de.teamlapen.vampirism.core.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Invisible, saved vehicle used to seat a player on a throne. */
public final class SitEntity extends Entity {
    @Nullable
    private Vec3 playerPosition;
    private boolean removing;

    public SitEntity(@NotNull EntityType<? extends SitEntity> type, @NotNull Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static @NotNull SitEntity create(@NotNull Level level, @NotNull BlockPos thronePos,
                                             @NotNull Vec3 playerPosition) {
        SitEntity seat = ModEntities.SIT.create(level);
        if (seat == null) {
            throw new IllegalStateException("Registered throne seat entity could not be created");
        }
        seat.setPos(thronePos.getX() + 0.5D, thronePos.getY() + 0.5D, thronePos.getZ() + 0.5D);
        seat.noPhysics = true;
        seat.setPlayerPosition(playerPosition);
        return seat;
    }

    /** Finds seats only in the throne's loaded block neighborhood; there is no world-wide cache. */
    public static @NotNull java.util.List<SitEntity> at(@NotNull Level level, @NotNull BlockPos thronePos) {
        AABB search = new AABB(thronePos).inflate(0.25D);
        return level.getEntitiesOfClass(SitEntity.class, search,
                seat -> seat.blockPosition().equals(thronePos));
    }

    @Override
    public @NotNull Vec3 getDismountLocationForPassenger(@NotNull LivingEntity passenger) {
        if (passenger instanceof Player && playerPosition != null) {
            Vec3 requested = playerPosition;
            BlockPos below = BlockPos.containing(requested.x, requested.y - 1.0D, requested.z);
            if (!level().getBlockState(below).isFaceSturdy(level(), below, Direction.UP, SupportType.FULL)) {
                requested = requested.add(0.0D, 1.0D, 0.0D);
            }
            discard();
            if (isSafeDismount(passenger, requested)) {
                return requested;
            }
            Vec3 vanilla = super.getDismountLocationForPassenger(passenger);
            if (isSafeDismount(passenger, vanilla)) {
                return vanilla;
            }
            return passenger.position();
        }
        discard();
        return super.getDismountLocationForPassenger(passenger);
    }

    private boolean isSafeDismount(LivingEntity passenger, Vec3 position) {
        AABB passengerBox = passenger.getBoundingBox().move(position.subtract(passenger.position()));
        return !level().containsAnyLiquid(passengerBox) && level().noCollision(passenger, passengerBox);
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (removing) {
            super.remove(reason);
            return;
        }
        removing = true;
        try {
            ejectPassengers();
            super.remove(reason);
        } finally {
            removing = false;
        }
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
        if (tag.contains("playerPosX", CompoundTag.TAG_DOUBLE)
                && tag.contains("playerPosY", CompoundTag.TAG_DOUBLE)
                && tag.contains("playerPosZ", CompoundTag.TAG_DOUBLE)) {
            playerPosition = new Vec3(tag.getDouble("playerPosX"), tag.getDouble("playerPosY"), tag.getDouble("playerPosZ"));
        } else {
            playerPosition = null;
        }
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
        if (playerPosition != null) {
            tag.putDouble("playerPosX", playerPosition.x);
            tag.putDouble("playerPosY", playerPosition.y);
            tag.putDouble("playerPosZ", playerPosition.z);
        }
    }

    @Override
    public @NotNull Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    public void setPlayerPosition(@Nullable Vec3 position) {
        playerPosition = position;
    }

    @Nullable
    public Vec3 getPlayerPosition() {
        return playerPosition;
    }
}
