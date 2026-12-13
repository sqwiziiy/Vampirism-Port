package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public record ServerboundActionBindingPacket(int actionBindingId, @Nullable ResourceLocation actionId) implements IMessage.IServerBoundMessage {

    private static final int MIN_BINDING = 0;
    private static final int MAX_BINDING = 9;

    public ServerboundActionBindingPacket(int actionBindingId, @Nullable IAction<?> action) {
        this(actionBindingId, action == null ? null : RegUtil.id(action));
    }

    static void encode(@NotNull ServerboundActionBindingPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeVarInt(msg.actionBindingId);
        buf.writeBoolean(msg.actionId != null);
        if (msg.actionId != null) {
            buf.writeResourceLocation(msg.actionId);
        }
    }

    static @NotNull ServerboundActionBindingPacket decode(@NotNull FriendlyByteBuf buf) {
        int binding = buf.readVarInt();
        ResourceLocation action = buf.readBoolean() ? buf.readResourceLocation() : null;
        return new ServerboundActionBindingPacket(binding, action);
    }

    static void handle(@NotNull ServerboundActionBindingPacket msg, @NotNull ServerPlayer player) {
        if (msg.actionBindingId < MIN_BINDING || msg.actionBindingId > MAX_BINDING) {
            return;
        }
        IAction<?> action = msg.actionId == null ? null : RegUtil.getAction(msg.actionId);
        if (msg.actionId != null && action == null) {
            return;
        }
        FactionPlayerHandler.getOpt(player).ifPresent(handler -> {
            if (action == null || handler.getCurrentFactionPlayer()
                    .map(fp -> action.matchesFaction(fp.getFaction()))
                    .orElse(false)) {
                handler.setBoundAction(msg.actionBindingId, action, true, false);
            }
        });
    }
}
