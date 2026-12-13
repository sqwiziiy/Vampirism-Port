package de.teamlapen.vampirism.network;

import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import de.teamlapen.vampirism.api.entity.player.task.ITaskInstance;
import de.teamlapen.vampirism.entity.player.tasks.TaskInstance;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Packet for syncing task status updates from server to client
 * Used to update TaskBoardMenu with available tasks and completion status
 */
public record ClientboundTaskStatusPacket(Set<ITaskInstance> available,
                                          Set<UUID> completableTasks,
                                          Map<UUID, Map<ResourceLocation, Integer>> completedRequirements,
                                          int containerId, UUID taskBoardId) {

    public static final ResourceLocation ID = new ResourceLocation("vampirism", "task_status_packet");

    /**
     * Encode packet to buffer
     */
    static void encode(@NotNull ClientboundTaskStatusPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeUtf(msg.taskBoardId.toString());
        buf.writeVarInt(msg.containerId);
        buf.writeVarInt(msg.completableTasks.size());
        msg.completableTasks.forEach(buf::writeUUID);
        buf.writeVarInt(msg.available.size());
        msg.available.forEach(ins -> ins.encode(buf));
        buf.writeVarInt(msg.completedRequirements.size());
        msg.completedRequirements.forEach(((id, resourceLocations) -> {
            buf.writeVarInt(resourceLocations.size());
            buf.writeUUID(id);
            resourceLocations.forEach((loc, val) -> {
                buf.writeResourceLocation(loc);
                buf.writeVarInt(val);
            });
        }));
    }

    /**
     * Decode packet from buffer
     */
    static @NotNull ClientboundTaskStatusPacket decode(@NotNull FriendlyByteBuf buf) {
        UUID taskBoardId = UUID.fromString(buf.readUtf());
        int containerId = buf.readVarInt();
        int completableTaskSize = buf.readVarInt();
        Set<UUID> completableTasks = Sets.newHashSetWithExpectedSize(completableTaskSize);
        for (int i = 0; i < completableTaskSize; i++) {
            completableTasks.add(buf.readUUID());
        }
        int taskSize = buf.readVarInt();
        Set<ITaskInstance> taskInstances = Sets.newHashSetWithExpectedSize(taskSize);
        for (int i = 0; i < taskSize; i++) {
            taskInstances.add(buf.readJsonWithCodec(TaskInstance.CODEC));
        }
        int completedReqSize = buf.readVarInt();
        Map<UUID, Map<ResourceLocation, Integer>> completedRequirements = Maps.newHashMapWithExpectedSize(completedReqSize);
        for (int i = 0; i < completedReqSize; ++i) {
            int l = buf.readVarInt();
            UUID id = buf.readUUID();
            Map<ResourceLocation, Integer> req = Maps.newHashMapWithExpectedSize(l);
            for (; l > 0; --l) {
                req.put(buf.readResourceLocation(), buf.readVarInt());
            }
            completedRequirements.put(id, req);
        }
        return new ClientboundTaskStatusPacket(taskInstances, completableTasks, completedRequirements, containerId, taskBoardId);
    }

    /**
     * Send packet to client
     */
    public static void send(@NotNull ServerPlayer player, @NotNull ClientboundTaskStatusPacket packet) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        encode(packet, buf);
        ServerPlayNetworking.send(player, ID, buf);
    }

    /**
     * @param available             all available tasks for the task board
     * @param completableTasks      UUIDs of tasks that can be completed
     * @param completedRequirements all requirements of the visible tasks that are already completed
     * @param containerId           the id of the TaskBoardMenu
     * @param taskBoardId           the task board id
     */
    public ClientboundTaskStatusPacket(@NotNull Set<ITaskInstance> available, Set<UUID> completableTasks, @NotNull Map<UUID, Map<ResourceLocation, Integer>> completedRequirements, int containerId, UUID taskBoardId) {
        this.available = available;
        this.completableTasks = completableTasks;
        this.completedRequirements = completedRequirements;
        this.containerId = containerId;
        this.taskBoardId = taskBoardId;
    }
}
