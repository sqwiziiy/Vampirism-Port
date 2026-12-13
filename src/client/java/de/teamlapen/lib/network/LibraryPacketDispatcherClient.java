package de.teamlapen.lib.network;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import de.teamlapen.lib.VampLib;

/**
 * Client-side setup for {@link LibraryPacketDispatcher}.
 * Registers S2C receivers and sets the C2S send hook.
 */
@Environment(EnvType.CLIENT)
public class LibraryPacketDispatcherClient {

    public static void init() {
        LibraryPacketDispatcher dispatcher = (LibraryPacketDispatcher) VampLib.dispatcher;

        // Set hook for C2S sending from client
        dispatcher.setClientSendHook((channelId, buf) ->
                ClientPlayNetworking.send(channelId, buf)
        );

        // Register S2C receivers for all clientbound packets
        dispatcher.clientBoundHandlers.forEach((channelId, handler) ->
                ClientPlayNetworking.registerGlobalReceiver(channelId, (client, netHandler, buf, responseSender) -> {
                    var copy = PacketByteBufs.copy(buf);
                    client.execute(() -> handler.accept(copy));
                })
        );

        // Install the actual packet handler
        ClientboundUpdateEntityPacketHandler.install();
    }
}
