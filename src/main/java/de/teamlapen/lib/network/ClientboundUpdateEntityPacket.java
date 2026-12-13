package de.teamlapen.lib.network;

import de.teamlapen.lib.HelperRegistry;
import de.teamlapen.lib.lib.network.ISyncable;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Does Entity or Entity component updates.
 * Entity components that want to use this, have to be registered in {@link HelperRegistry}
 */
public class ClientboundUpdateEntityPacket implements IMessage.IClientBoundMessage {

    public static final ResourceLocation CHANNEL_ID = new ResourceLocation("teamlapenlib", "update_entity");
    private static final Logger LOGGER = LogManager.getLogger();

    static void encode(@NotNull ClientboundUpdateEntityPacket msg, @NotNull FriendlyByteBuf buf) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("id", msg.id);
        if (msg.data != null) tag.put("data", msg.data);
        if (msg.caps != null)  tag.put("caps", msg.caps);
        if (msg.playerItself) tag.putBoolean("itself", true);
        buf.writeNbt(tag);
    }

    static @NotNull ClientboundUpdateEntityPacket decode(@NotNull FriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        ClientboundUpdateEntityPacket pkt = new ClientboundUpdateEntityPacket();
        pkt.id = tag.getInt("id");
        if (tag.contains("data")) pkt.data = tag.getCompound("data");
        if (tag.contains("caps")) pkt.caps = tag.getCompound("caps");
        if (tag.contains("itself")) pkt.playerItself = tag.getBoolean("itself");
        return pkt;
    }

    /** Handle on client thread. Actual implementation in ClientboundUpdateEntityPacketHandler (client source set). */
    public static void handleOnClient(@NotNull ClientboundUpdateEntityPacket message) {
        // Delegates to client-side handler set by VampirismModFabricClient
        if (clientHandler != null) clientHandler.accept(message);
    }

    /** Set by client init to avoid direct Minecraft.getInstance() reference in common code. */
    public static java.util.function.Consumer<ClientboundUpdateEntityPacket> clientHandler;

    static void handleComponent(Entity e, ResourceLocation key, CompoundTag data) {
        var compKey = HelperRegistry.getSyncableEntityCaps().get(key);
        if (compKey == null && e instanceof Player) {
            compKey = HelperRegistry.getSyncablePlayerCaps().get(key);
        }
        if (compKey == null) {
            LOGGER.warn("Component with key {} is not registered in the HelperRegistry", key);
        } else {
            final var finalKey = compKey;
            finalKey.get(e).ifPresent(inst -> inst.loadUpdateFromNBT(data));
        }
    }

    public static @NotNull ClientboundUpdateEntityPacket create(ISyncable.@NotNull ISyncableEntityCapabilityInst cap) {
        CompoundTag data = new CompoundTag();
        cap.writeFullUpdateToNBT(data);
        return create(cap, data);
    }

    public static @NotNull ClientboundUpdateEntityPacket create(Mob entity, ISyncable.ISyncableEntityCapabilityInst... caps) {
        if (!(entity instanceof ISyncable)) {
            throw new IllegalArgumentException("Entity has to implement ISyncable");
        }
        ClientboundUpdateEntityPacket packet = create(caps);
        packet.data = new CompoundTag();
        ((ISyncable) entity).writeFullUpdateToNBT(packet.data);
        return packet;
    }

    public static @NotNull ClientboundUpdateEntityPacket create(ISyncable.ISyncableEntityCapabilityInst @NotNull ... caps) {
        ClientboundUpdateEntityPacket packet = new ClientboundUpdateEntityPacket();
        packet.id = caps[0].getTheEntityID();
        packet.caps = new CompoundTag();
        for (ISyncable.ISyncableEntityCapabilityInst cap : caps) {
            CompoundTag data = new CompoundTag();
            cap.writeFullUpdateToNBT(data);
            packet.caps.put(cap.getCapKey().toString(), data);
        }
        return packet;
    }

    public static @NotNull ClientboundUpdateEntityPacket create(ISyncable.@NotNull ISyncableEntityCapabilityInst cap, @NotNull CompoundTag data) {
        ClientboundUpdateEntityPacket packet = new ClientboundUpdateEntityPacket();
        packet.id = cap.getTheEntityID();
        packet.caps = new CompoundTag();
        packet.caps.put(cap.getCapKey().toString(), data);
        return packet;
    }

    public static @NotNull ClientboundUpdateEntityPacket create(Entity entity) {
        if (!(entity instanceof ISyncable)) {
            throw new IllegalArgumentException("Entity has to implement ISyncable");
        }
        ClientboundUpdateEntityPacket packet = new ClientboundUpdateEntityPacket();
        packet.id = entity.getId();
        packet.data = new CompoundTag();
        ((ISyncable) entity).writeFullUpdateToNBT(packet.data);
        return packet;
    }

    public static <T extends Entity & ISyncable> @NotNull ClientboundUpdateEntityPacket create(@NotNull T entity, CompoundTag data) {
        ClientboundUpdateEntityPacket packet = new ClientboundUpdateEntityPacket();
        packet.id = entity.getId();
        packet.data = data;
        return packet;
    }

    @Nullable
    public static ClientboundUpdateEntityPacket createJoinWorldPacket(Entity entity) {
        final List<ISyncable.ISyncableEntityCapabilityInst> capsToSync = new ArrayList<>();
        Collection<de.teamlapen.lib.lib.entity.IEntityComponentKey<ISyncable.ISyncableEntityCapabilityInst>> allKeys = null;
        if (entity instanceof PathfinderMob) {
            allKeys = HelperRegistry.getSyncableEntityCaps().values();
        } else if (entity instanceof Player) {
            allKeys = HelperRegistry.getSyncablePlayerCaps().values();
        }
        if (allKeys != null && !allKeys.isEmpty()) {
            for (var key : allKeys) {
                key.get(entity).ifPresent(capsToSync::add);
            }
        }
        if (!capsToSync.isEmpty()) {
            if (entity instanceof ISyncable) {
                return ClientboundUpdateEntityPacket.create((Mob) entity, capsToSync.toArray(new ISyncable.ISyncableEntityCapabilityInst[0]));
            } else {
                return ClientboundUpdateEntityPacket.create(capsToSync.toArray(new ISyncable.ISyncableEntityCapabilityInst[0]));
            }
        } else if (entity instanceof ISyncable) {
            return ClientboundUpdateEntityPacket.create(entity);
        } else {
            LOGGER.warn("There is nothing to update for entity {}", entity);
            return null;
        }
    }

    private int id;
    private CompoundTag data;
    private CompoundTag caps;
    private boolean playerItself = false;

    public ClientboundUpdateEntityPacket() {}

    public CompoundTag getCaps() { return caps; }
    public CompoundTag getData() { return data; }
    public int getId() { return id; }
    public boolean isPlayerItself() { return playerItself; }

    public @NotNull ClientboundUpdateEntityPacket markAsPlayerItself() {
        playerItself = true;
        return this;
    }
}
