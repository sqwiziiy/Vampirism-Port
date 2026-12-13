package de.teamlapen.vampirism.entity.player.skills;

import com.google.gson.*;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.network.ClientboundSkillTreePacket;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;


public class SkillTreeManager extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final Gson GSON = new GsonBuilder().registerTypeHierarchyAdapter(SkillNode.Builder.class, (JsonDeserializer<SkillNode.Builder>) (json, typeOfT, context) -> {
        JsonObject asObject = GsonHelper.convertToJsonObject(json, "skillnode");
        return SkillNode.Builder.deserialize(asObject, context);
    }).create();
    private static final ResourceLocation ID = new ResourceLocation("vampirism", "skill_tree");
    private static SkillTreeManager instance;

    public static @NotNull SkillTreeManager getInstance() {
        if (instance == null) {
            instance = new SkillTreeManager();
        }
        return instance;
    }

    private final SkillTree skillTree = new SkillTree();
    private MinecraftServer currentServer;

    private SkillTreeManager() {
        super(GSON, "vampirismskillnodes");
    }

    public @NotNull SkillTree getSkillTree() {
        return skillTree;
    }

    public void setCurrentServer(MinecraftServer server) {
        this.currentServer = server;
    }

    @Override
    protected void apply(@NotNull Map<ResourceLocation, JsonElement> resourceLocationJsonObjectMap, @NotNull ResourceManager iResourceManager, @NotNull ProfilerFiller iProfiler) {
        Map<ResourceLocation, SkillNode.Builder> parsed = new HashMap<>();
        resourceLocationJsonObjectMap.forEach((id, object) -> {
            try {
                SkillNode.Builder builder = GSON.fromJson(object, SkillNode.Builder.class);
                if (builder != null) {
                    parsed.put(id, builder);
                }
            } catch (IllegalArgumentException | JsonParseException e) {
                LOGGER.error("Failed to load skill node {}: {}", id, e.getMessage());
            }
        });

        LOGGER.info("Loading {} skill nodes into skill tree", parsed.size());
        skillTree.loadNodes(parsed);
        
        // Send to all clients if server is available
        if (currentServer != null) {
            LOGGER.info("Sending skill tree to all clients. Tree contains {} nodes", skillTree.getCopy().size());
            VampirismModFabric.dispatcher.sendToAll(new ClientboundSkillTreePacket(
                    skillTree.getCopy(), VampirismConfig.SERVER.unlockAllSkills.get()));
        } else {
            LOGGER.warn("Server not available, skill tree will be sent when server starts");
        }
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }
}
