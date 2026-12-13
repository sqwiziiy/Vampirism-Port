package de.teamlapen.lib.lib.network;

import de.teamlapen.lib.network.IMessage;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Handles packet registration and provides utility methods.
 * Subclass has to register packets.
 * Replaces Forge's SimpleChannel-based AbstractPacketDispatcher.
 */
public abstract class AbstractPacketDispatcher {

    /** Maps packet class → channel ResourceLocation for sending */
    private final Map<Class<?>, ResourceLocation> sendChannels = new HashMap<>();
    /** Maps packet class → encoder */
    @SuppressWarnings("rawtypes")
    private final Map<Class<?>, BiConsumer> encoders = new HashMap<>();

    public abstract void registerPackets();

    /**
     * Called from client init to register S2C packet receivers.
     * Override in subclasses that have clientbound packets.
     */
    public void registerClientPackets() {}

    /** Send S2C to a specific player. */
    public final void sendTo(@NotNull IMessage.IClientBoundMessage message, ServerPlayer player) {
        Objects.requireNonNull(message);
        ServerPlayNetworking.send(player, getChannelId(message), encode(message));
    }

    /** Send S2C to all connected players. */
    public final void sendToAll(IMessage.IClientBoundMessage message) {
        ResourceLocation channelId = getChannelId(message);
        // PlayerLookup.all requires a MinecraftServer reference; callers on server side have access via entity.level().
        // For the rare case this is called without entity context, we store the server in VampLib.
        de.teamlapen.lib.VampLib.withServer(server -> {
            if (server != null) {
                PlayerLookup.all(server).forEach(p -> ServerPlayNetworking.send(p, channelId, encode(message)));
            }
        });
    }

    /** Send S2C to players around a point. */
    public final void sendToAllAround(IMessage.IClientBoundMessage message, ResourceLocation dimension, double x, double y, double z, double range) {
        de.teamlapen.lib.VampLib.withServer(server -> {
            if (server != null) {
                net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimKey =
                        net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dimension);
                ServerLevel serverLevel = server.getLevel(dimKey);
                if (serverLevel != null) {
                    net.minecraft.core.BlockPos center = new net.minecraft.core.BlockPos((int) x, (int) y, (int) z);
                    double rangeSq = range * range;
                    serverLevel.players().stream()
                            .filter(p -> p.distanceToSqr(x, y, z) <= rangeSq)
                            .forEach(p -> ServerPlayNetworking.send(p, getChannelId(message), encode(message)));
                }
            }
        });
    }

    /** Send S2C to all players tracking the given entity (and the entity itself if player). */
    public final void sendToAllTrackingPlayers(IMessage.IClientBoundMessage message, Entity target) {
        if (target.level() instanceof ServerLevel) {
            ResourceLocation channelId = getChannelId(message);
            PlayerLookup.tracking(target).forEach(p -> ServerPlayNetworking.send(p, channelId, encode(message)));
        }
    }

    /**
     * Send C2S to the server. Must be called from client side.
     * Actual implementation provided by client init via {@link #clientSendHook}.
     */
    public final void sendToServer(IMessage.IServerBoundMessage message) {
        if (clientSendHook == null) throw new IllegalStateException("clientSendHook not set – call setClientSendHook on client init");
        clientSendHook.accept(getChannelId(message), encode(message));
    }

    /** Set by client init; avoids direct ClientPlayNetworking import in common code. */
    private java.util.function.BiConsumer<ResourceLocation, FriendlyByteBuf> clientSendHook;

    public void setClientSendHook(java.util.function.BiConsumer<ResourceLocation, FriendlyByteBuf> hook) {
        this.clientSendHook = hook;
    }

    // -------- Registration helpers --------

    protected <MSG extends IMessage.IClientBoundMessage> void registerClientBound(
            Class<MSG> messageType,
            ResourceLocation channelId,
            BiConsumer<MSG, FriendlyByteBuf> encoder,
            Function<FriendlyByteBuf, MSG> decoder,
            BiConsumer<MSG, ServerPlayer> onClient) {
        recordSend(messageType, channelId, encoder);
        // Client receiver registration stored for registerClientPackets()
        clientBoundHandlers.put(channelId, buf -> {
            MSG msg = decoder.apply(buf);
            onClient.accept(msg, null); // sender is null for S2C
        });
    }

    protected <MSG extends IMessage.IServerBoundMessage> void registerServerBound(
            Class<MSG> messageType,
            ResourceLocation channelId,
            BiConsumer<MSG, FriendlyByteBuf> encoder,
            Function<FriendlyByteBuf, MSG> decoder,
            BiConsumer<MSG, ServerPlayer> handler) {
        recordSend(messageType, channelId, encoder);
        ServerPlayNetworking.registerGlobalReceiver(channelId, (server, player, netHandler, buf, responseSender) -> {
            MSG msg = decoder.apply(buf);
            server.execute(() -> handler.accept(msg, player));
        });
    }

    /** Pending S2C handlers, applied in {@link #registerClientPackets()} on the client. */
    public final Map<ResourceLocation, java.util.function.Consumer<FriendlyByteBuf>> clientBoundHandlers = new HashMap<>();

    @SuppressWarnings("unchecked")
    private <MSG> void recordSend(Class<MSG> cls, ResourceLocation channelId, BiConsumer<MSG, FriendlyByteBuf> encoder) {
        sendChannels.put(cls, channelId);
        encoders.put(cls, encoder);
    }

    @SuppressWarnings("unchecked")
    private <MSG> FriendlyByteBuf encode(MSG msg) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        ((BiConsumer<MSG, FriendlyByteBuf>) encoders.get(msg.getClass())).accept(msg, buf);
        return buf;
    }

    private ResourceLocation getChannelId(Object msg) {
        ResourceLocation id = sendChannels.get(msg.getClass());
        if (id == null) throw new IllegalArgumentException("Packet type not registered: " + msg.getClass());
        return id;
    }
}
