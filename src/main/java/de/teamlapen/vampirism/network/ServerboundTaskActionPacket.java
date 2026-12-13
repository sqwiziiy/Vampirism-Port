package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.TaskManager;
import de.teamlapen.vampirism.inventory.TaskMenu;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

import static de.teamlapen.vampirism.VampirismModFabric.REGISTRY_NAMESPACE;

public record ServerboundTaskActionPacket(UUID task, UUID entityId,
                                          TaskMenu.TaskAction action) implements IMessage.IServerBoundMessage, FabricPacket {

    public static final ResourceLocation ID = new ResourceLocation(REGISTRY_NAMESPACE, "task_action");
    public static final PacketType<ServerboundTaskActionPacket> TYPE = PacketType.create(ID, ServerboundTaskActionPacket::new);

    public ServerboundTaskActionPacket(@NotNull FriendlyByteBuf buf) {
        this(buf.readUUID(), buf.readUUID(), readAction(buf));
    }

    private static TaskMenu.TaskAction readAction(@NotNull FriendlyByteBuf buf) {
        int ordinal = buf.readVarInt();
        TaskMenu.TaskAction[] actions = TaskMenu.TaskAction.values();
        return ordinal >= 0 && ordinal < actions.length ? actions[ordinal] : null;
    }

    @Override
    public void write(@NotNull FriendlyByteBuf buf) {
        buf.writeUUID(this.task);
        buf.writeUUID(this.entityId);
        buf.writeVarInt(this.action.ordinal());
    }

    @Override
    public @NotNull PacketType<?> getType() {
        return TYPE;
    }

    public static void handle(@NotNull ServerboundTaskActionPacket msg, @NotNull ServerPlayer player) {
        FactionPlayerHandler.getCurrentFactionPlayer(player)
                .map(IFactionPlayer::getTaskManager)
                .filter(TaskManager.class::isInstance)
                .map(TaskManager.class::cast)
                .ifPresent(m -> m.handleTaskActionMessage(msg));
    }
}
