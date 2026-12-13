package de.teamlapen.lib.network;

import de.teamlapen.lib.VampLib;
import de.teamlapen.lib.lib.network.ISyncable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Request an update packet for the player's components (e.g. on World join)
 */
public class ServerboundRequestPlayerUpdatePacket implements IMessage.IServerBoundMessage {

    public static final ResourceLocation CHANNEL_ID = new ResourceLocation("teamlapenlib", "req_player_update");

    static void encode(ServerboundRequestPlayerUpdatePacket msg, FriendlyByteBuf buf) {
        // no payload
    }

    static ServerboundRequestPlayerUpdatePacket decode(FriendlyByteBuf buf) {
        return new ServerboundRequestPlayerUpdatePacket();
    }

    /** Handle on server thread. */
    static void handle(final ServerboundRequestPlayerUpdatePacket pkt, ServerPlayer player) {
        if (player != null) {
            ClientboundUpdateEntityPacket update = ClientboundUpdateEntityPacket.createJoinWorldPacket(player);
            if (update != null) {
                update.markAsPlayerItself();
                VampLib.dispatcher.sendTo(update, player);
            }
        }
    }
}
