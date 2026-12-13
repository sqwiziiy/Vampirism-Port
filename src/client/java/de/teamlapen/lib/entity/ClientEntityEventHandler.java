package de.teamlapen.lib.entity;

import de.teamlapen.lib.HelperRegistry;
import de.teamlapen.lib.VampLib;
import de.teamlapen.lib.network.ServerboundRequestPlayerUpdatePacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/**
 * Library's entity event handler to do client-sided stuff
 */
@Environment(EnvType.CLIENT)
public class ClientEntityEventHandler {

    public static void register() {
        // Client player logged in / respawned → request player update from server
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (HelperRegistry.getSyncablePlayerCaps().size() > 0) {
                VampLib.dispatcher.sendToServer(new ServerboundRequestPlayerUpdatePacket());
            }
        });
    }
}
