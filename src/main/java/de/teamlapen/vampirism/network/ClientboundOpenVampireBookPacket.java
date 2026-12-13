package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/** Transient request for the client to display the selected Vampire Book. */
public record ClientboundOpenVampireBookPacket(String bookId) implements IMessage.IClientBoundMessage {
    public static Consumer<ClientboundOpenVampireBookPacket> clientHandler;

    static void encode(@NotNull ClientboundOpenVampireBookPacket message, @NotNull FriendlyByteBuf buffer) {
        buffer.writeUtf(message.bookId());
    }

    static @NotNull ClientboundOpenVampireBookPacket decode(@NotNull FriendlyByteBuf buffer) {
        return new ClientboundOpenVampireBookPacket(buffer.readUtf());
    }

    static void handleOnClient(@NotNull ClientboundOpenVampireBookPacket message) {
        if (clientHandler != null) {
            clientHandler.accept(message);
        }
    }
}
