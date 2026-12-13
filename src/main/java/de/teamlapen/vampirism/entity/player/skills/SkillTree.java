package de.teamlapen.vampirism.entity.player.skills;


import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.entity.player.skills.ISkillType;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public class SkillTree {
    private final static Logger LOGGER = LogManager.getLogger();
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");

    private final Map<ResourceLocation, SkillNode> rootNodes = new HashMap<>();
    /**
     * Stores values relevant for rendering the skill menu. Only filled on client
     */
    private final Map<ResourceLocation, Integer[]> skillNodeSizeMap = new HashMap<>();
    private @NotNull Map<ResourceLocation, SkillNode> allNodes = new HashMap<>();
    private int lastUnresolvedNodeCount;
    private int lastSyncedRootDefinitionCount;

    public @NotNull Map<ResourceLocation, SkillNode.Builder> getCopy() {
        Map<ResourceLocation, SkillNode.Builder> map = new HashMap<>();
        // Phase 58D: Include root nodes in the packet data sent to client
        // This ensures lord root nodes (vampire_lord, hunter_lord) are available on client
        for (SkillNode root : rootNodes.values()) {
            map.put(root.getId(), root.getCopy());
            addChildrenCopyToMap(root, map);
        }
        return map;
    }

    /**
     * Returns a list of values relevant for rendering.
     * See {@link SkillTree#createDisplayInfo(SkillNode)} for content info
     */
    @Environment(EnvType.CLIENT)
    public Integer[] getDisplayInfo(ResourceLocation faction) {
        if (!skillNodeSizeMap.containsKey(faction)) {
            skillNodeSizeMap.put(faction, createDisplayInfo(getRootNodeForFaction(faction)));
        }
        return skillNodeSizeMap.get(faction);
    }

    @Nullable
    public SkillNode getNodeFromId(ResourceLocation id) {
        return allNodes.get(id);
    }

    @NotNull
    public SkillNode getRootNodeForFaction(ResourceLocation id) {
        if (!rootNodes.containsKey(id)) {
            throw new IllegalStateException("Faction " + id + " does not have a root skill");
        }
        return rootNodes.get(id);
    }

    @NotNull
    public SkillNode getRootNodeForFaction(@NotNull ResourceLocation id, @NotNull ISkillType type) {
        ResourceLocation skillId = type.createIdForFaction(id);
        if (!rootNodes.containsKey(skillId)) {
            throw new IllegalStateException("Faction " + skillId + " does not have a root skill");
        }
        return rootNodes.get(skillId);
    }

    /**
     * Phase 22C: Get all root nodes in the tree
     * @return Collection of root skill nodes
     */
    @NotNull
    public java.util.Collection<SkillNode> getRootNodes() {
        return rootNodes.values();
    }

    /**
     * Phase 22C: Get all nodes in the tree (including root and children)
     * @return Collection of all skill nodes
     */
    @NotNull
    public java.util.Collection<SkillNode> getNodes() {
        return allNodes.values();
    }

    public int getLastUnresolvedNodeCount() {
        return lastUnresolvedNodeCount;
    }

    public int getLastSyncedRootDefinitionCount() {
        return lastSyncedRootDefinitionCount;
    }

    /**
     * Phase 25A: Find the node containing the given skill
     * @param skill The skill to search for
     * @return The SkillNode containing this skill, or null if not found
     */
    @Nullable
    public SkillNode getNodeForSkill(@NotNull ISkill<?> skill) {
        for (SkillNode node : allNodes.values()) {
            if (node.containsSkill(skill)) {
                return node;
            }
        }
        return null;
    }

    public static int getTreeWidth(@NotNull SkillNode node) {
        int max = node.getElements().length * 26 + ((node.getElements().length - 1) * 10);

        int children = node.getChildren().size() > 0 ? (node.getChildren().size() - 1) * 30 : 0;
        for (SkillNode child : node.getChildren()) {
            children += getTreeWidth(child);
        }

        return Math.max(max, children);
    }

    public static int getTreeHeight(@NotNull SkillNode node) {
        int max = 0;
        for (SkillNode child : node.getChildren()) {
            // this value should be synced with the skill screen renderer
            max = Math.max(max, getTreeHeight(child) + 50);
        }
        return max;
    }

    /**
     * Initialized with root nodes so skill before the actual tree is received
     */
    public void initRootSkills() {
        //Built root nodes
        rootNodes.clear();
        for (IPlayableFaction<?> faction : VampirismAPI.factionRegistry().getPlayableFactions()) {
            for (ISkillType value : VampirismAPI.skillManager().getSkillTypes()) {
                if (value.isForFaction(faction)) {
                    SkillNode rootNode = new SkillNode(faction, ((SkillManager) VampirismAPI.skillManager()).getRootSkill(faction, value), value);
                    rootNodes.put(rootNode.getId(), rootNode);
                }
            }
        }
    }

    public void loadNodes(@NotNull Map<ResourceLocation, SkillNode.Builder> nodes) {
        LOGGER.info("SkillTree: Starting to load {} skill nodes from data...", nodes.size());
        nodes = new HashMap<>(nodes);
        lastUnresolvedNodeCount = 0;
        lastSyncedRootDefinitionCount = 0;

        Map<ResourceLocation, SkillNode> builtNodes = new HashMap<>();
        //Built root nodes
        rootNodes.clear();
        for (IPlayableFaction<?> faction : VampirismAPI.factionRegistry().getPlayableFactions()) {
            for (ISkillType value : VampirismAPI.skillManager().getSkillTypes()) {
                if (value.isForFaction(faction)) {
                    try {
                        SkillNode rootNode = new SkillNode(faction, ((SkillManager) VampirismAPI.skillManager()).getRootSkill(faction, value), value);
                        builtNodes.put(rootNode.getId(), rootNode);
                        rootNodes.put(rootNode.getId(), rootNode);
                        LOGGER.info("Root node created: id={} faction={} type={}", rootNode.getId(), faction.getID(), value.getRegistryName());
                    } catch (Exception e) {
                        LOGGER.error("Failed to create root node for faction={} type={}: {}", faction.getID(), value.getRegistryName(), e.getMessage());
                    }
                }
            }
        }

        // Root definitions can be included in sync packets. Roots are created programmatically
        // above, so consume these packet entries and keep child-parent links intact.
        Iterator<Map.Entry<ResourceLocation, SkillNode.Builder>> rootIterator = nodes.entrySet().iterator();
        while (rootIterator.hasNext()) {
            Map.Entry<ResourceLocation, SkillNode.Builder> entry = rootIterator.next();
            SkillNode.Builder builder = entry.getValue();
            if (builder.parentId == null && builder.mergeId == null) {
                if (builtNodes.containsKey(entry.getKey())) {
                    lastSyncedRootDefinitionCount++;
                } else {
                    LOGGER.warn("Received unknown root skill node definition {} during sync", entry.getKey());
                }
                rootIterator.remove();
            }
        }

        //Merge
        Iterator<Map.Entry<ResourceLocation, SkillNode.Builder>> it = nodes.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ResourceLocation, SkillNode.Builder> entry = it.next();
            SkillNode.Builder builder = entry.getValue();
            if (builder.mergeId != null) {
                SkillNode.Builder b = nodes.get(builder.mergeId);
                if (b == null) {
                    LOGGER.error("Could not load skill node {} because merge target {} couldn't be found", entry.getKey(), builder.mergeId);
                } else {
                    b.skills.addAll(builder.skills);
                }
                it.remove();
            }
        }

        while (!nodes.isEmpty()) {
            boolean flag = false;
            Iterator<Map.Entry<ResourceLocation, SkillNode.Builder>> iterator = nodes.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<ResourceLocation, SkillNode.Builder> entry = iterator.next();
                ResourceLocation id = entry.getKey();
                SkillNode.Builder builder = entry.getValue();

                if (builder.parentId != null) {
                    SkillNode parent = builtNodes.get(builder.parentId);
                    if (parent != null) {
                        if (!builder.checkSkillFaction(parent.getFaction())) {
                            LOGGER.error("Cannot create skill node {} because skills do not match the derived faction {}", id, parent.getFaction());
                        } else {
                            builtNodes.put(id, builder.build(id, parent));
                        }
                        iterator.remove();
                        flag = true;
                    }
                }
            }
            if (!flag) {//Went through all builders but could not create a single one. So we can stop here
                for (Map.Entry<ResourceLocation, SkillNode.Builder> entry : nodes.entrySet()) {
                    LOGGER.error("Could not load skill node (probably parent invalid) {}: {}", entry.getKey(), entry.getValue());
                }
                break;
            }
        }
        lastUnresolvedNodeCount = nodes.size();
        this.allNodes = builtNodes;
        int lordRootCount = 0;
        for (ResourceLocation nodeId : rootNodes.keySet()) {
            if (nodeId.getPath().contains("lord")) {
                lordRootCount++;
            }
        }
        LOGGER.info("SkillTree loaded: total_nodes={} child_nodes={} root_nodes={} lord_roots={}",
                builtNodes.size(), builtNodes.size() - rootNodes.size(), rootNodes.size(), lordRootCount);
        if (LORD_DEBUG) {
            LOGGER.info("[VAMPIRISM LORD DEBUG] skill tree load result totalNodes={} rootNodes={} lordRoots={} packetRootDefs={} orphanNodes={}",
                    builtNodes.size(), rootNodes.size(), lordRootCount, lastSyncedRootDefinitionCount, lastUnresolvedNodeCount);
        }
    }

    @Environment(EnvType.CLIENT)
    public void updateRenderInfo() {
        for (SkillNode n : rootNodes.values()) {
            setRenderPos(n, 0);
        }
    }

    private void addChildrenCopyToMap(@NotNull SkillNode n, @NotNull Map<ResourceLocation, SkillNode.Builder> map) {
        for (SkillNode c : n.getChildren()) {
            map.put(c.getId(), c.getCopy());
            addChildrenCopyToMap(c, map);
        }
    }

    /**
     * Counts the amount of end points in this tree
     */
    private int calculateEndPoints(@NotNull SkillNode start) {
        if (start.getChildren().size() == 0) {
            return 1;
        }
        int count = 0;
        for (SkillNode node : start.getChildren()) {
            count += calculateEndPoints(node);
        }
        return count;
    }

    private int calculateMaxSkillDepth(@NotNull SkillNode start) {
        int max = start.getDepth();
        for (SkillNode node : start.getChildren()) {
            int n = calculateMaxSkillDepth(node);
            if (n > max) max = n;
        }
        return max;
    }

    private int calculateMaxSkillsPerNode(@NotNull SkillNode start) {
        int max = start.getElements().length;
        for (SkillNode node : start.getChildren()) {
            int n = calculateMaxSkillsPerNode(node);
            if (n > max) max = n;
        }
        return max;
    }

    private Integer @NotNull [] createDisplayInfo(@NotNull SkillNode root) {
        Integer[] info = new Integer[3];
        info[0] = calculateEndPoints(root);
        info[1] = calculateMaxSkillsPerNode(root);
        info[2] = calculateMaxSkillDepth(root) + 1;
        return info;
    }

    /**
     * Calculate and set the render position for the given node using the given column as center
     */
    @Environment(EnvType.CLIENT)
    private void setRenderPos(@NotNull SkillNode base, int column) {
        int left = -(base.getElements().length * 2 - 1) / 2;
        for (ISkill<?> skill : base.getElements()) {
            skill.setRenderPos(base.getDepth() * 2, column + left);
            left += 2;
        }
        int[] widths = new int[base.getChildren().size()];
        int total = 0;
        for (int i = 0; i < widths.length; i++) {
            SkillNode node = base.getChildren().get(i);
            widths[i] = calculateMaxSkillsPerNode(node) * calculateEndPoints(node) * 2;
            total += widths[i];
        }
        left = -(total) / 2;
        for (int i = 0; i < widths.length; i++) {
            setRenderPos(base.getChildren().get(i), column + left + widths[i] / 2);
            left += widths[i];
        }
    }
}
