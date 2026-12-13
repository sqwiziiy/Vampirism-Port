package de.teamlapen.vampirism.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientboundPresentationConfigPacketTest {
    @Test
    void versionedPacketRoundTripsServerPresentationValues() {
        ClientboundPresentationConfigPacket packet = new ClientboundPresentationConfigPacket(900, 40);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ClientboundPresentationConfigPacket.encode(packet, buffer);
            assertEquals(packet, ClientboundPresentationConfigPacket.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void packetValidatesForgeConfigBoundsAndSchema() {
        assertTrue(new ClientboundPresentationConfigPacket(5, 0).isValid());
        assertTrue(new ClientboundPresentationConfigPacket(Integer.MAX_VALUE, 100).isValid());
        assertFalse(new ClientboundPresentationConfigPacket(4, 25).isValid());
        assertFalse(new ClientboundPresentationConfigPacket(1600, 101).isValid());

        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeByte(ClientboundPresentationConfigPacket.SCHEMA_VERSION + 1);
            assertThrows(IllegalArgumentException.class, () -> ClientboundPresentationConfigPacket.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
