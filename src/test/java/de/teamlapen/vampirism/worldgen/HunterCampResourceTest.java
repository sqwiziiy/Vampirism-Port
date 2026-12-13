package de.teamlapen.vampirism.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HunterCampResourceTest {
    @Test
    void structureResourceUsesCanonicalIdAndFabricBiomeHolderTag() {
        JsonObject structure = resource("data/vampirism/worldgen/structure/hunter_camp.json");

        assertEquals("vampirism:hunter_camp", structure.get("type").getAsString());
        assertEquals("#vampirism:has_structure/hunter_tent", structure.get("biomes").getAsString());
        assertTrue(structure.getAsJsonObject("spawn_overrides").isEmpty());
        assertEquals("surface_structures", structure.get("step").getAsString());
        assertEquals("beard_thin", structure.get("terrain_adaptation").getAsString());
        assertFalse(structure.get("biomes").isJsonObject(), "Forge-only forge:and/not codec must not leak into Fabric JSON");
    }

    @Test
    void structureSetPreservesForgeRandomSpreadAndVillageExclusion() {
        JsonObject set = resource("data/vampirism/worldgen/structure_set/hunter_camp.json");
        JsonObject placement = set.getAsJsonObject("placement");
        JsonObject exclusion = placement.getAsJsonObject("exclusion_zone");
        JsonObject entry = set.getAsJsonArray("structures").get(0).getAsJsonObject();

        assertEquals("minecraft:random_spread", placement.get("type").getAsString());
        assertEquals(9, placement.get("spacing").getAsInt());
        assertEquals(6, placement.get("separation").getAsInt());
        assertEquals(1724616580, placement.get("salt").getAsInt());
        assertEquals("linear", placement.get("spread_type").getAsString());
        assertEquals("minecraft:villages", exclusion.get("other_set").getAsString());
        assertEquals(2, exclusion.get("chunk_count").getAsInt());
        assertEquals(1, set.getAsJsonArray("structures").size());
        assertEquals("vampirism:hunter_camp", entry.get("structure").getAsString());
        assertEquals(1, entry.get("weight").getAsInt());
    }

    @Test
    void hunterTentBiomeTagMatchesPinnedForgeValues() {
        JsonObject tag = resource("data/vampirism/tags/worldgen/biome/has_structure/hunter_tent.json");
        JsonArray values = tag.getAsJsonArray("values");
        List<String> actual = values.asList().stream().map(element -> element.getAsString()).toList();

        assertFalse(tag.get("replace").getAsBoolean());
        assertEquals(List.of(
                "#minecraft:is_badlands",
                "#minecraft:is_forest",
                "#minecraft:is_taiga",
                "minecraft:plains",
                "minecraft:desert",
                "minecraft:meadow",
                "minecraft:snowy_plains",
                "minecraft:sparse_jungle"), actual);
    }

    private static JsonObject resource(String path) {
        InputStream stream = HunterCampResourceTest.class.getClassLoader().getResourceAsStream(path);
        assertNotNull(stream, "Missing resource " + path);
        try (InputStream input = stream;
             InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (Exception exception) {
            throw new AssertionError("Could not parse resource " + path, exception);
        }
    }
}
