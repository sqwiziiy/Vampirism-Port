package de.teamlapen.vampirism;

import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.skills.SkillTreeManager;
import de.teamlapen.vampirism.data.reloadlistener.BloodValuesReloadListener;
import de.teamlapen.vampirism.data.reloadlistener.SingleJigsawReloadListener;
import de.teamlapen.vampirism.network.ClientboundSkillTreePacket;
import de.teamlapen.vampirism.network.ClientboundPresentationConfigPacket;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Phase 22D: Fabric event handler for general game events.
 * Handles skill tree resource loading and player login synchronization.
 */
public class GeneralEventHandler {
    
    private static final Logger LOGGER = LogManager.getLogger();

    public static void register() {
        // Phase 22D: Register SkillTreeManager as a resource reload listener
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(SkillTreeManager.getInstance());
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new SingleJigsawReloadListener());
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new BloodValuesReloadListener());
        LOGGER.info("Registered SkillTreeManager, SingleJigsawReloadListener, and BloodValuesReloadListener as resource reload listeners");
        
        // Phase 22D: Track server instance for packet sending
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            SkillTreeManager.getInstance().setCurrentServer(server);
            LOGGER.info("Server started, SkillTreeManager ready");
        });
        
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SkillTreeManager.getInstance().setCurrentServer(null);
            LOGGER.info("Server stopped");
        });
        
        // Phase 22D: Send skill tree to client when player joins
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();

            boolean adminLikePlayer = !server.isDedicatedServer() || player.hasPermissions(2);
            if (adminLikePlayer && !FabricLoader.getInstance().isModLoaded("guideapi_vp")
                    && VampirismConfig.consumeGuideApiNotice()) {
                player.sendSystemMessage(Component.translatable("text.vampirism.guideapi_available.first"));
                player.sendSystemMessage(Component.translatable("text.vampirism.guideapi_available.download"));
            }
            
            // Send skill tree to joining player
            ClientboundSkillTreePacket packet = new ClientboundSkillTreePacket(
                SkillTreeManager.getInstance().getSkillTree().getCopy(),
                VampirismConfig.SERVER.unlockAllSkills.get()
            );
            VampirismModFabric.dispatcher.sendTo(packet, player);
            if (ServerPlayNetworking.canSend(player, de.teamlapen.vampirism.network.VampirismPacketIds.PRESENTATION_CONFIG)) {
                VampirismModFabric.dispatcher.sendTo(ClientboundPresentationConfigPacket.fromServerConfig(), player);
            } else {
                LOGGER.warn("Client {} does not advertise Vampirism presentation config channel; using client defaults",
                        player.getGameProfile().getName());
            }
            if (ServerPlayNetworking.canSend(player, de.teamlapen.vampirism.network.VampirismPacketIds.VISUAL_CONFIG)) {
                VampirismModFabric.dispatcher.sendTo(
                        de.teamlapen.vampirism.network.ClientboundVisualConfigPacket.fromServerConfig(), player);
            }
            LOGGER.debug("Sent skill tree with {} nodes to player {}",
                packet.nodes().size(), player.getName().getString());
        });
    }
}
