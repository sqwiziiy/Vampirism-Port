package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

public record ServerboundDeleteRefinementPacket(IRefinementItem.AccessorySlotType slot) implements IMessage.IServerBoundMessage {

    private static final IRefinementItem.AccessorySlotType[] SLOT_VALUES = IRefinementItem.AccessorySlotType.values();

    static void encode(@NotNull ServerboundDeleteRefinementPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeVarInt(msg.slot.ordinal());
    }

    static @NotNull ServerboundDeleteRefinementPacket decode(@NotNull FriendlyByteBuf buf) {
        int ordinal = buf.readVarInt();
        if (ordinal < 0 || ordinal >= SLOT_VALUES.length) {
            throw new IllegalArgumentException(
                    "ServerboundDeleteRefinementPacket: invalid slot ordinal " + ordinal
                    + " (must be 0–" + (SLOT_VALUES.length - 1) + ")");
        }
        return new ServerboundDeleteRefinementPacket(SLOT_VALUES[ordinal]);
    }

    static void handle(@NotNull ServerboundDeleteRefinementPacket msg, @NotNull ServerPlayer player) {
        FactionPlayerHandler.getCurrentFactionPlayer(player).ifPresent(factionPlayer -> {
            factionPlayer.getSkillHandler().removeRefinementItem(msg.slot);
            FactionPlayerHandler.syncFactionPlayerComponent(factionPlayer);
        });
    }
}
