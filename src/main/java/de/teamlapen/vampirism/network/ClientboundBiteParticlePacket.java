package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/** Transient server-authoritative event to render the particles for a successful bite. */
public record ClientboundBiteParticlePacket(int biterEntityId, int victimEntityId)
        implements IMessage.IClientBoundMessage {

    /** Installed by client initialization to keep client rendering out of common code. */
    public static Consumer<ClientboundBiteParticlePacket> clientHandler;

    static void encode(@NotNull ClientboundBiteParticlePacket message, @NotNull FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.biterEntityId());
        buffer.writeVarInt(message.victimEntityId());
    }

    static @NotNull ClientboundBiteParticlePacket decode(@NotNull FriendlyByteBuf buffer) {
        return new ClientboundBiteParticlePacket(buffer.readVarInt(), buffer.readVarInt());
    }

    static void handleOnClient(@NotNull ClientboundBiteParticlePacket message) {
        if (clientHandler != null) {
            clientHandler.accept(message);
        }
    }
}
