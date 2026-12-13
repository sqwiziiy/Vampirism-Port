package de.teamlapen.vampirism.entity.player.skills;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.network.ClientboundSkillTreePacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.jetbrains.annotations.NotNull;

/**
 * Phase 21V: Client-side manager for the skill tree.
 * Receives skill tree structure from server via ClientboundSkillTreePacket.
 */
@Environment(EnvType.CLIENT)
public class ClientSkillTreeManager {
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");
    private final SkillTree skillTree = new SkillTree();

    public @NotNull SkillTree getSkillTree() {
        return skillTree;
    }

    public void init() {
        skillTree.initRootSkills();
    }

    /**
     * Phase 21V: Called when ClientboundSkillTreePacket is received from server.
     * Updates the client-side skill tree with server data.
     */
    public void loadUpdate(@NotNull ClientboundSkillTreePacket msg) {
        skillTree.loadNodes(msg.nodes());
        skillTree.updateRenderInfo();
        if (LORD_DEBUG) {
            int totalNodes = skillTree.getNodes().size();
            int rootNodes = skillTree.getRootNodes().size();
            int lordRoots = (int) skillTree.getRootNodes().stream().filter(node -> node.getId().getPath().contains("lord")).count();
            VampirismModFabric.LOGGER.info("[VAMPIRISM LORD DEBUG] client skill packet applied totalNodes={} rootNodes={} lordRoots={} orphanNodes={} packetRootDefs={} packetSize={}",
                    totalNodes, rootNodes, lordRoots, skillTree.getLastUnresolvedNodeCount(),
                    skillTree.getLastSyncedRootDefinitionCount(), msg.nodes().size());
        }
    }
}
