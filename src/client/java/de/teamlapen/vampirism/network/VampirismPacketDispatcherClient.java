package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.client.audio.MotherBossMusicClient;
import de.teamlapen.vampirism.inventory.TaskBoardMenu;
import de.teamlapen.vampirism.inventory.TaskMenu;
import de.teamlapen.vampirism.inventory.VampirismMenu;
import de.teamlapen.vampirism.client.renderer.BloodVisionClientSettings;
import de.teamlapen.vampirism.client.renderer.ServerVisualConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Client-only packet registration for Vampirism S2C receivers and C2S send hook.
 */
@Environment(EnvType.CLIENT)
public final class VampirismPacketDispatcherClient {

    private VampirismPacketDispatcherClient() {}

    public static void init() {
        VampirismModFabric.dispatcher.setClientSendHook(ClientPlayNetworking::send);
        ClientboundBiteParticlePacketHandler.install();
        ClientboundOpenVampireBookPacketHandler.install();
        ClientboundPresentationConfigPacket.clientHandler = BloodVisionClientSettings::apply;
        ClientboundVisualConfigPacket.clientHandler = ServerVisualConfig::apply;
        VampirismModFabric.dispatcher.clientBoundHandlers.forEach((channelId, handler) ->
                ClientPlayNetworking.registerGlobalReceiver(channelId, (client, netHandler, buf, responseSender) -> {
                    if (channelId.equals(VampirismPacketIds.VISUAL_CONFIG)) {
                        // Decode this small immutable snapshot before returning the packet buffer.
                        // A queued snapshot must not override defaults in a different connection.
                        var snapshot = ClientboundVisualConfigPacket.decode(buf);
                        client.execute(() -> {
                            if (client.getConnection() == netHandler) ClientboundVisualConfigPacket.handle(snapshot);
                        });
                        return;
                    }
                    var copy = PacketByteBufs.copy(buf);
                    client.execute(() -> handler.accept(copy));
                })
        );

        ClientPlayNetworking.registerGlobalReceiver(ClientboundBossEventSoundPacket.ID,
                (client, handler, buf, responseSender) -> {
                    var copy = PacketByteBufs.copy(buf);
                    var bossEventId = copy.readUUID();
                    var soundId = copy.readResourceLocation();
                    client.execute(() -> MotherBossMusicClient.receive(bossEventId, soundId));
                });
        
        // Register Task System packets (Phase 20C)
        registerTaskPacketHandlers();
    }
    
    private static void registerTaskPacketHandlers() {
        // ClientboundTaskPacket handler
        ClientPlayNetworking.registerGlobalReceiver(ClientboundTaskPacket.ID, (client, handler, buf, responseSender) -> {
            ClientboundTaskPacket packet = ClientboundTaskPacket.decode(buf);
            client.execute(() -> {
                if (client.player != null) {
                    AbstractContainerMenu container = client.player.containerMenu;
                    if (packet.containerId() == container.containerId && container instanceof VampirismMenu vampirismMenu) {
                        vampirismMenu.init(packet.taskWrappers(), packet.completableTasks(), packet.completedRequirements());
                    }
                }
            });
        });
        
        // ClientboundTaskStatusPacket handler
        ClientPlayNetworking.registerGlobalReceiver(ClientboundTaskStatusPacket.ID, (client, handler, buf, responseSender) -> {
            ClientboundTaskStatusPacket packet = ClientboundTaskStatusPacket.decode(buf);
            client.execute(() -> {
                if (client.player != null) {
                    AbstractContainerMenu container = client.player.containerMenu;
                    if (packet.containerId() == container.containerId && container instanceof TaskBoardMenu taskBoardMenu) {
                        taskBoardMenu.init(packet.available(), packet.completableTasks(), packet.completedRequirements(), packet.taskBoardId());
                    }
                }
            });
        });
    }
}
