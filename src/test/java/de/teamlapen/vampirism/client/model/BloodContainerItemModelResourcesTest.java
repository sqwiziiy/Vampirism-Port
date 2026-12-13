package de.teamlapen.vampirism.client.model;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloodContainerItemModelResourcesTest {
    private static final Path RESOURCES = Path.of("src/main/resources/assets/vampirism");

    @Test
    void allOverlayModelsAndTheirParentsAndTexturesResolve() throws IOException {
        JsonObject item = readModel("models/item/blood_container.json");
        assertEquals("vampirism:block/blood_container/blood_container", item.get("parent").getAsString());
        assertFalse(item.has("overrides"), "selection is stack-aware in the client wrapper");

        Set<String> visited = new HashSet<>();
        requireModelChain("vampirism:block/blood_container/blood_container", visited, new HashSet<>());
        for (int level = 1; level <= 14; level++) {
            requireModelChain("vampirism:block/blood_container/blood_" + level, visited, new HashSet<>());
            requireModelChain("vampirism:block/blood_container/impure_blood_" + level, visited, new HashSet<>());
        }
        assertTrue(Files.isRegularFile(RESOURCES.resolve("textures/block/blood_still.png")));
        assertTrue(Files.isRegularFile(RESOURCES.resolve("textures/block/impure_blood_still.png")));
        assertEquals(29, visited.size(), "base plus 28 overlays should be reachable");
    }

    @Test
    void pluginTargetsOnlyInventoryModelAndPreservesClientInitializerRegistrations() throws IOException {
        String plugin = Files.readString(Path.of("src/client/java/de/teamlapen/vampirism/client/model/BloodContainerItemModelPlugin.java"));
        String initializer = Files.readString(Path.of("src/client/java/de/teamlapen/vampirism/VampirismModFabricClient.java"));
        assertTrue(plugin.contains("new ModelResourceLocation("));
        assertTrue(plugin.contains("\"blood_container\"), \"inventory\""));
        assertTrue(plugin.contains("ModelModifier.WRAP_PHASE"));
        assertTrue(plugin.contains("context.addModels(overlayIds)"));
        assertTrue(plugin.contains("BloodContainerItemBakedModel.wrap"));
        assertTrue(initializer.contains("BloodContainerItemModelPlugin.register();"));
        assertTrue(initializer.contains("registerItemColors();"));
        assertTrue(initializer.contains("registerItemModelPredicates();"));
    }

    private static void requireModelChain(String id, Set<String> visited, Set<String> ancestors) throws IOException {
        String key = id.startsWith("vampirism:") ? id.substring("vampirism:".length()) : id;
        if (key.startsWith("minecraft:")) {
            return;
        }
        assertTrue(ancestors.add(key), "model parent cycle at " + id);
        visited.add(key);
        JsonObject model = readModel("models/" + key + ".json");
        if (model.has("parent")) {
            requireModelChain(model.get("parent").getAsString(), visited, ancestors);
        }
        ancestors.remove(key);
        if (model.has("textures")) {
            for (var entry : model.getAsJsonObject("textures").entrySet()) {
                String texture = entry.getValue().getAsString();
                if (texture.startsWith("#")) {
                    continue;
                }
                int colon = texture.indexOf(':');
                String namespace = colon < 0 ? "minecraft" : texture.substring(0, colon);
                String path = colon < 0 ? texture : texture.substring(colon + 1);
                if (namespace.equals("vampirism")) {
                    assertTrue(Files.isRegularFile(RESOURCES.resolve("textures/" + path + ".png")),
                            "missing texture " + texture + " referenced by " + id);
                }
            }
        }
    }

    private static JsonObject readModel(String relativePath) throws IOException {
        Path path = RESOURCES.resolve(relativePath);
        assertTrue(Files.isRegularFile(path), "missing model " + relativePath);
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
