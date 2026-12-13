package de.teamlapen.vampirism.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import de.teamlapen.vampirism.client.renderer.ServerVisualConfig;
import de.teamlapen.vampirism.config.VampirismConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientboundVisualConfigPacketTest {
    @org.junit.jupiter.api.AfterEach
    void resetPresentationState() {
        ServerVisualConfig.reset();
        VampirismConfig.BALANCE.vpMaxYellowBorderPercentage.reset();
        VampirismConfig.BALANCE.vrVistaMod.reset();
        VampirismConfig.SERVER.enforceRenderForestFog.reset();
    }

    @Test
    void versionedPacketRoundTripsBoundedServerVisualValues() {
        ClientboundVisualConfigPacket packet = new ClientboundVisualConfigPacket(35, 1.75, true);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ClientboundVisualConfigPacket.encode(packet, buffer);
            assertEquals(packet, ClientboundVisualConfigPacket.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void packetRejectsValuesOutsideForgeBoundsAndUnknownSchema() {
        assertTrue(new ClientboundVisualConfigPacket(0, 0, false).isValid());
        assertTrue(new ClientboundVisualConfigPacket(100, 10, true).isValid());
        assertFalse(new ClientboundVisualConfigPacket(-1, 1, false).isValid());
        assertFalse(new ClientboundVisualConfigPacket(101, 1, false).isValid());
        assertFalse(new ClientboundVisualConfigPacket(50, Double.NaN, false).isValid());
        assertFalse(new ClientboundVisualConfigPacket(50, Double.POSITIVE_INFINITY, false).isValid());
        assertFalse(new ClientboundVisualConfigPacket(50, 10.1, false).isValid());

        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeByte(ClientboundVisualConfigPacket.SCHEMA_VERSION + 1);
            assertThrows(IllegalArgumentException.class, () -> ClientboundVisualConfigPacket.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void clientApplyUsesServerOverridesAndDisconnectResetDoesNotLeakAcrossWorlds() {
        VampirismConfig.CLIENT.renderVampireForestFog.set(false);
        ServerVisualConfig.reset();
        assertTrue(ServerVisualConfig.shouldRenderVampireForestFog(true));
        assertFalse(ServerVisualConfig.shouldRenderVampireForestFog(false));

        ServerVisualConfig.apply(new ClientboundVisualConfigPacket(35, 1.75, true));
        assertEquals(35, ServerVisualConfig.maxYellowBorderPercent());
        assertEquals(1.75, ServerVisualConfig.vistaFogMultiplier());
        assertTrue(ServerVisualConfig.shouldRenderVampireForestFog(false));

        ServerVisualConfig.apply(new ClientboundVisualConfigPacket(80, 2.0, false));
        assertFalse(ServerVisualConfig.shouldRenderVampireForestFog(false));
        ServerVisualConfig.reset();
        assertEquals(100, ServerVisualConfig.maxYellowBorderPercent());
        assertEquals(1.0, ServerVisualConfig.vistaFogMultiplier());
        assertFalse(ServerVisualConfig.shouldRenderVampireForestFog(false));
    }
}
