package de.teamlapen.lib.network;

import de.teamlapen.lib.LIBREFERENCE;
import de.teamlapen.lib.lib.network.AbstractPacketDispatcher;
import net.minecraft.resources.ResourceLocation;

/**
 * PacketDispatcher implementation used by the library mod.
 * ONLY FOR INTERNAL USAGE.
 * Client-side receiver registration is handled by LibraryPacketDispatcherClient.
 */
public class LibraryPacketDispatcher extends AbstractPacketDispatcher {

    public LibraryPacketDispatcher() {
        super();
    }

    @Override
    public void registerPackets() {
        // C2S
        registerServerBound(
                ServerboundRequestPlayerUpdatePacket.class,
                ServerboundRequestPlayerUpdatePacket.CHANNEL_ID,
                ServerboundRequestPlayerUpdatePacket::encode,
                ServerboundRequestPlayerUpdatePacket::decode,
                ServerboundRequestPlayerUpdatePacket::handle
        );
        // S2C – handler stored in clientBoundHandlers; applied by LibraryPacketDispatcherClient
        registerClientBound(
                ClientboundUpdateEntityPacket.class,
                ClientboundUpdateEntityPacket.CHANNEL_ID,
                ClientboundUpdateEntityPacket::encode,
                ClientboundUpdateEntityPacket::decode,
                (msg, player) -> ClientboundUpdateEntityPacket.handleOnClient(msg)
        );
    }
}

