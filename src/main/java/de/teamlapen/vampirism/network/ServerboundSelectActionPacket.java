package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.actions.IActionHandler;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.util.RegUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public record ServerboundSelectActionPacket(@Nullable ResourceLocation actionId) implements IMessage.IServerBoundMessage {
    private static final Logger LOGGER = LogManager.getLogger(ServerboundSelectActionPacket.class);

    public ServerboundSelectActionPacket(@Nullable IAction<?> action) {
        this(action == null ? null : RegUtil.id(action));
    }

    static void encode(@NotNull ServerboundSelectActionPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeBoolean(msg.actionId != null);
        if (msg.actionId != null) {
            buf.writeResourceLocation(msg.actionId);
        }
    }

    static @NotNull ServerboundSelectActionPacket decode(@NotNull FriendlyByteBuf buf) {
        return new ServerboundSelectActionPacket(buf.readBoolean() ? buf.readResourceLocation() : null);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static void handle(@NotNull ServerboundSelectActionPacket msg, @NotNull ServerPlayer player) {
        IAction<?> action = msg.actionId == null ? null : RegUtil.getAction(msg.actionId);
        if (msg.actionId != null && action == null) {
            LOGGER.warn("Player {} tried to select unknown action {}", player.getGameProfile().getName(), msg.actionId);
            return;
        }
        FactionPlayerHandler.getCurrentFactionPlayer(player).ifPresent(factionPlayer -> {
            if (action != null && !action.matchesFaction(factionPlayer.getFaction())) {
                LOGGER.warn("Player {} tried to select action {} for another faction", player.getGameProfile().getName(), msg.actionId);
                return;
            }
            IActionHandler actionHandler = factionPlayer.getActionHandler();
            actionHandler.setSelectedAction((IAction) action);
            FactionPlayerHandler.syncFactionPlayerComponent(factionPlayer);
        });
    }
}
