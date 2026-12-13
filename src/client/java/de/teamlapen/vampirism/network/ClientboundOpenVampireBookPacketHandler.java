package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.client.gui.screens.VampireBookScreen;
import de.teamlapen.vampirism.util.VampireBookManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;

/** Client-thread screen owner for the transient open-book packet. */
@Environment(EnvType.CLIENT)
public final class ClientboundOpenVampireBookPacketHandler {
    private ClientboundOpenVampireBookPacketHandler() {
    }

    public static void install() {
        ClientboundOpenVampireBookPacket.clientHandler = message -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.setScreen(new VampireBookScreen(
                    VampireBookManager.getInstance().getBookById(message.bookId())));
        };
    }
}
