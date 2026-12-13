package de.teamlapen.vampirism.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HunterOutpostWorldgenResourceTest {
    private static final List<String> VARIANTS = List.of("plains", "desert", "badlands", "vampire_forest");
    private static final List<String> STRUCTURE_IDS = List.of(
            "vampirism:hunter_outpost_plains",
            "vampirism:hunter_outpost_desert",
            "vampirism:hunter_outpost_vampire_forest",
            "vampirism:hunter_outpost_badlands");
    private static final List<String> POOL_SUFFIXES = poolSuffixes();

    @Test
    void sharedStructureSetRetainsForgeSpacingSaltAndAllFourWeightedVariants() {
        JsonObject set = resource("data/vampirism/worldgen/structure_set/hunter_outpost.json");
        JsonObject placement = set.getAsJsonObject("placement");
        assertEquals("minecraft:random_spread", placement.get("type").getAsString());
        assertEquals(45, placement.get("spacing").getAsInt());
        assertEquals(25, placement.get("separation").getAsInt());
        assertEquals(36413509, placement.get("salt").getAsInt());

        JsonArray entries = set.getAsJsonArray("structures");
        assertEquals(4, entries.size());
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            JsonObject entry = entries.get(i).getAsJsonObject();
            ids.add(entry.get("structure").getAsString());
            assertEquals(1, entry.get("weight").getAsInt());
        }
        assertEquals(STRUCTURE_IDS, ids);
        assertEquals(4, ids.stream().distinct().count());
    }

    @Test
    void allStructureDefinitionsMatchForgeJigsawSettingsAndFabricHunterSpawnGroup() {
        for (String variant : VARIANTS) {
            JsonObject structure = resource("data/vampirism/worldgen/structure/hunter_outpost_" + variant + ".json");
            assertEquals("minecraft:jigsaw", structure.get("type").getAsString());
            assertEquals("#vampirism:has_structure/outpost/" + variant, structure.get("biomes").getAsString());
            assertEquals(80, structure.get("max_distance_from_center").getAsInt());
            assertEquals("WORLD_SURFACE_WG", structure.get("project_start_to_heightmap").getAsString());
            assertEquals(7, structure.get("size").getAsInt());
            assertEquals(0, structure.getAsJsonObject("start_height").get("absolute").getAsInt());
            assertEquals("surface_structures", structure.get("step").getAsString());
            assertEquals("beard_thin", structure.get("terrain_adaptation").getAsString());
            assertTrue(structure.get("use_expansion_hack").getAsBoolean());
            JsonObject overrides = structure.getAsJsonObject("spawn_overrides");
            assertTrue(overrides.has("vampirism_hunter"), "outpost override must decode under Forge's serialized Hunter category");
            assertFalse(overrides.has("monster"), "Hunter outpost entries must not consume the vanilla monster override");
            assertEquals(1, overrides.size());
            JsonArray spawns = overrides.getAsJsonObject("vampirism_hunter").getAsJsonArray("spawns");
            assertEquals(2, spawns.size());
            assertSpawn(spawns.get(0).getAsJsonObject(), "vampirism:hunter", 80, 2, 4);
            assertSpawn(spawns.get(1).getAsJsonObject(), "vampirism:advanced_hunter", 20, 1, 22);
            assertEquals("vampirism:hunter_outpost/" + variant + "/plate", structure.get("start_pool").getAsString());
        }
    }

    @Test
    void vampireForestSpawnersRemainInTheDedicatedForgeVampireCategory() {
        JsonObject biome = resource("data/vampirism/worldgen/biome/vampire_forest.json");
        JsonObject spawners = biome.getAsJsonObject("spawners");
        assertTrue(spawners.has("vampirism_vampire"));
        assertFalse(spawners.has("monster"), "vampires and barons must not be added to the vanilla monster bucket");
        assertEquals(2, spawners.getAsJsonArray("vampirism_vampire").size());
        assertSpawn(spawners.getAsJsonArray("vampirism_vampire").get(0).getAsJsonObject(), "vampirism:vampire", 80, 1, 3);
        assertSpawn(spawners.getAsJsonArray("vampirism_vampire").get(1).getAsJsonObject(), "vampirism:vampire_baron", 27, 1, 1);
    }

    @Test
    void biomeTagsMatchPinnedForgeEligibilityUsingFabricBiomeTags() {
        Map<String, List<String>> expected = Map.of(
                "plains", List.of("#c:plains", "#minecraft:is_forest"),
                "desert", List.of("#c:desert"),
                "badlands", List.of("#minecraft:is_badlands"));
        for (Map.Entry<String, List<String>> entry : expected.entrySet()) {
            JsonObject tag = resource("data/vampirism/tags/worldgen/biome/has_structure/outpost/" + entry.getKey() + ".json");
            assertTrue(!tag.has("replace") || !tag.get("replace").getAsBoolean());
            JsonArray values = tag.getAsJsonArray("values");
            List<String> actual = new ArrayList<>();
            for (int i = 0; i < values.size(); i++) actual.add(values.get(i).getAsString());
            assertEquals(entry.getValue(), actual);
        }
        JsonObject forest = resource("data/vampirism/tags/worldgen/biome/has_structure/outpost/vampire_forest.json");
        assertEquals(List.of("vampirism:vampire_forest"), strings(forest.getAsJsonArray("values")));
    }

    @Test
    void everyVariantPoolHasForgeFallbackProjectionWeightsAndExistingTemplates() {
        for (String variant : VARIANTS) {
            for (String suffix : POOL_SUFFIXES) {
                String poolPath = "data/vampirism/worldgen/template_pool/hunter_outpost/" + variant + "/" + suffix;
                JsonObject pool = resource(poolPath);
                assertEquals("minecraft:empty", pool.get("fallback").getAsString(), poolPath);
                JsonArray elements = pool.getAsJsonArray("elements");
                assertEquals(suffix.equals("plate.json") ? 6 : 1, elements.size(), poolPath);
                for (int i = 0; i < elements.size(); i++) {
                    JsonObject weighted = elements.get(i).getAsJsonObject();
                    assertEquals(1, weighted.get("weight").getAsInt(), poolPath);
                    JsonObject element = weighted.getAsJsonObject("element");
                    assertEquals("minecraft:single_pool_element", element.get("element_type").getAsString(), poolPath);
                    assertEquals("terrain_matching", element.get("projection").getAsString(), poolPath);
                    assertTrue(element.getAsJsonObject("processors").getAsJsonArray("processors").isEmpty(), poolPath);
                    String location = element.get("location").getAsString();
                    assertTrue(location.startsWith("vampirism:hunter_outpost/" + variant + "/"), location);
                    assertNotNull(stream("data/vampirism/structures/" + location.substring("vampirism:".length()) + ".nbt"), location);
                }
            }
        }
    }

    @Test
    void allOutpostJigsawTemplateTargetsResolveToRegisteredPools() throws Exception {
        for (String variant : VARIANTS) {
            int templateCount = 0;
            int jigsawCount = 0;
            for (String relative : templatePaths()) {
                String resourcePath = "data/vampirism/structures/hunter_outpost/" + variant + "/" + relative;
                InputStream raw = stream(resourcePath);
                assertNotNull(raw, "Missing template " + resourcePath);
                try (InputStream input = raw) {
                    CompoundTag root = NbtIo.readCompressed(input);
                    ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
                    ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
                    assertTrue(!palette.isEmpty(), resourcePath);
                    templateCount++;
                    for (int i = 0; i < blocks.size(); i++) {
                        CompoundTag block = blocks.getCompound(i);
                        int stateId = block.getInt("state");
                        assertTrue(stateId >= 0 && stateId < palette.size(), resourcePath);
                        if (!"minecraft:jigsaw".equals(palette.getCompound(stateId).getString("Name"))) continue;
                        CompoundTag data = block.getCompound("nbt");
                        String poolId = data.getString("pool");
                        if (poolId.isBlank() || "minecraft:empty".equals(poolId)) continue;
                        String target = "data/" + poolId.replace(":", "/worldgen/template_pool/") + ".json";
                        assertNotNull(stream(target), resourcePath + " references missing jigsaw pool " + poolId);
                        jigsawCount++;
                    }
                }
            }
            assertEquals(22, templateCount, variant);
            assertTrue(jigsawCount > 0, "Expected jigsaw pool connections in " + variant + " templates");
        }
    }

    private static void assertSpawn(JsonObject spawn, String id, int weight, int min, int max) {
        assertEquals(id, spawn.get("type").getAsString());
        assertEquals(weight, spawn.get("weight").getAsInt());
        assertEquals(min, spawn.get("minCount").getAsInt());
        assertEquals(max, spawn.get("maxCount").getAsInt());
    }

    private static List<String> poolSuffixes() {
        List<String> suffixes = new ArrayList<>();
        suffixes.add("plate.json");
        for (int plate = 1; plate <= 3; plate++) {
            for (int side = 1; side <= 4; side++) suffixes.add("plate/plate_" + plate + "/side_" + side + ".json");
        }
        suffixes.addAll(List.of("wall/corner.json", "wall/gate.json", "wall/straight.json", "wall/straight_long.json"));
        return suffixes;
    }

    private static List<String> templatePaths() {
        List<String> paths = new ArrayList<>();
        for (int plate = 1; plate <= 3; plate++) {
            int bases = plate == 2 ? 4 : 1;
            for (int base = 1; base <= bases; base++) paths.add("plate/plate_" + plate + "/base_" + base + ".nbt");
            for (int side = 1; side <= 4; side++) paths.add("plate/plate_" + plate + "/side_" + side + ".nbt");
        }
        paths.addAll(List.of("wall/wall_corner.nbt", "wall/wall_gate.nbt", "wall/wall_straight.nbt", "wall/wall_straight_long.nbt"));
        return paths;
    }

    private static List<String> strings(JsonArray values) {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) result.add(values.get(i).getAsString());
        return result;
    }

    private static JsonObject resource(String path) {
        InputStream input = stream(path);
        assertNotNull(input, "Missing resource " + path);
        try (InputStream stream = input;
             InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (Exception exception) {
            throw new AssertionError("Could not parse resource " + path, exception);
        }
    }

    private static InputStream stream(String path) {
        return HunterOutpostWorldgenResourceTest.class.getClassLoader().getResourceAsStream(path);
    }
}
