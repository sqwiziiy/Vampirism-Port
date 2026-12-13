package de.teamlapen.vampirism.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.teamlapen.vampirism.entity.player.TaskManager;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.*;

/**
 * Packet for syncing task data from server to client
 * Used to update VampirismMenu with task wrappers and completion status
 */
public record ClientboundTaskPacket(int containerId,
                                    Map<UUID, TaskManager.TaskWrapper> taskWrappers,
                                    Map<UUID, Set<UUID>> completableTasks,
                                    Map<UUID, Map<UUID, Map<ResourceLocation, Integer>>> completedRequirements) {

    public static final ResourceLocation ID = new ResourceLocation("vampirism", "task_packet");

    private static final Codec<UUID> UUID_CODEC = Codec.STRING.comapFlatMap(s -> {
        try {
            return DataResult.success(UUID.fromString(s));
        } catch (Exception e) {
            return DataResult.error(() -> "Invalid UUID: " + s);
        }
    }, UUID::toString).stable();

    private static final Codec<Set<UUID>> SET_CODEC = UUID_CODEC.listOf().comapFlatMap(s -> {
        try {
            return DataResult.success((Set<UUID>) new HashSet<>(s));
        } catch (Exception e) {
            return DataResult.error(() -> "Invalid List");
        }
    }, ArrayList::new).stable();

    private static final Codec<ClientboundTaskPacket> CODEC = RecordCodecBuilder.create(func -> {
        return func.group(
                Codec.INT.fieldOf("containerId").forGetter(ClientboundTaskPacket::containerId),
                Codec.unboundedMap(UUID_CODEC, TaskManager.TaskWrapper.CODEC).fieldOf("taskWrappers").forGetter(ClientboundTaskPacket::taskWrappers),
                Codec.unboundedMap(UUID_CODEC, SET_CODEC).fieldOf("completableTasks").forGetter(ClientboundTaskPacket::completableTasks),
                Codec.unboundedMap(UUID_CODEC, Codec.unboundedMap(UUID_CODEC, Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT))).fieldOf("completedRequirements").forGetter(ClientboundTaskPacket::completedRequirements)
        ).apply(func, ClientboundTaskPacket::new);
    });

    /**
     * Encode packet to buffer
     */
    public static void encode(@NotNull ClientboundTaskPacket msg, @NotNull FriendlyByteBuf buffer) {
        buffer.writeJsonWithCodec(CODEC, msg);
    }

    /**
     * Decode packet from buffer
     */
    public static @NotNull ClientboundTaskPacket decode(@NotNull FriendlyByteBuf buffer) {
        return buffer.readJsonWithCodec(CODEC);
    }

    /**
     * Send packet to client
     */
    public static void send(@NotNull ServerPlayer player, @NotNull ClientboundTaskPacket packet) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        encode(packet, buf);
        ServerPlayNetworking.send(player, ID, buf);
    }

}
