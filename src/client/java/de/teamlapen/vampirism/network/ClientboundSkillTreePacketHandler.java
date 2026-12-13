package de.teamlapen.vampirism.network;

import de.teamlapen.vampirism.client.gui.screens.skills.SkillTreeHolder;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.skills.ClientSkillTreeManager;
import de.teamlapen.vampirism.entity.player.skills.SkillTreeManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * Phase 21V: Client-side handler for {@link ClientboundSkillTreePacket}.
 * Installed during client init in VampirismModFabricClient.
 *
 * Phase 21Z: Wraps packet processing in Minecraft.getInstance().execute() to ensure
 * it runs on the main render thread after registries are safe to access.
 */
@Environment(EnvType.CLIENT)
public class ClientboundSkillTreePacketHandler {

    private static final Logger LOGGER = LogManager.getLogger();
    private static ClientSkillTreeManager skillTreeManager;

    public static void install(@NotNull ClientSkillTreeManager manager) {
        skillTreeManager = manager;
        ClientboundSkillTreePacket.clientHandler = ClientboundSkillTreePacketHandler::handle;
    }

    private static void handle(@NotNull ClientboundSkillTreePacket message) {
        // Phase 21Z: Execute on main render thread to avoid race conditions with registry access
        Minecraft.getInstance().execute(() -> {
            VampirismConfig.CLIENT.serverUnlockAllSkills.set(message.unlockAllSkillsAtMaxLevel());
            if (skillTreeManager == null) {
                LOGGER.error("Cannot handle skill tree packet because ClientSkillTreeManager is null");
                return;
            }
            
            LOGGER.info("Processing skill tree packet with {} nodes", message.nodes().size());
            skillTreeManager.loadUpdate(message);
            // SkillHandler uses the common SkillTreeManager for client-side validation too.
            // Mirror the server-synced tree there so dedicated clients validate against the same graph as the UI.
            SkillTreeManager.getInstance().getSkillTree().loadNodes(skillTreeManager.getSkillTree().getCopy());
            
            // Phase 21X: Update SkillTreeHolder so SkillsScreen can access the tree
            SkillTreeHolder.setClientTree(skillTreeManager.getSkillTree());
            
            LOGGER.info("Skill tree loaded successfully");
        });
    }
}
