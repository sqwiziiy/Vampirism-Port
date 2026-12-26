package de.teamlapen.vampirism.world.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.teamlapen.vampirism.core.ModLootTables;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WeakHeartLootResourceTest {
    private static final Path DATA = Path.of("src/main/resources/data");
    private static final String NORMAL = "vampirism:human_heart";
    private static final String WEAK = "vampirism:weak_human_heart";

    @Test
    void bothHunterTablesRetainOriginalEligibilityChanceAndUnrelatedPool() throws Exception {
        JsonArray previousAccessoryPool = null;
        for (String id : List.of("hunter", "hunter_imob")) {
            JsonObject table = JsonParser.parseString(Files.readString(
                    DATA.resolve("vampirism/loot_tables/entities/" + id + ".json"))).getAsJsonObject();
            assertEquals("minecraft:entity", table.get("type").getAsString());
            assertEquals("vampirism:entities/" + id, table.get("random_sequence").getAsString());

            JsonArray pools = table.getAsJsonArray("pools");
            assertEquals(2, pools.size(), "do not add an independent heart-drop pool");
            JsonObject pool = pools.get(0).getAsJsonObject();
            assertEquals(1.0, pool.get("rolls").getAsDouble());
            assertEquals(0.0, pool.get("bonus_rolls").getAsDouble());
            assertEquals(1, pool.getAsJsonArray("conditions").size());
            assertEquals("minecraft:killed_by_player",
                    pool.getAsJsonArray("conditions").get(0).getAsJsonObject().get("condition").getAsString());

            assertEquals(1, pool.getAsJsonArray("entries").size());
            JsonObject entry = pool.getAsJsonArray("entries").get(0).getAsJsonObject();
            assertEquals("minecraft:alternatives", entry.get("type").getAsString());
            JsonArray children = entry.getAsJsonArray("children");
            assertEquals(2, children.size());
            JsonObject normal = children.get(0).getAsJsonObject();
            JsonObject weak = children.get(1).getAsJsonObject();
            assertEquals(NORMAL, normal.get("name").getAsString());
            assertEquals(WEAK, weak.get("name").getAsString());
            assertFalse(normal.has("functions"), "normal count unchanged");
            assertFalse(weak.has("functions"), "weak fallback exactly one item");

            JsonArray originalRoll = normal.getAsJsonArray("conditions");
            assertEquals(1, originalRoll.size());
            JsonObject rng = originalRoll.get(0).getAsJsonObject();
            assertEquals("minecraft:random_chance_with_looting", rng.get("condition").getAsString());
            assertEquals(0.33, rng.get("chance").getAsDouble());
            assertEquals(0.005, rng.get("looting_multiplier").getAsDouble());
            JsonArray fallbackConditions = weak.getAsJsonArray("conditions");
            assertEquals(2, fallbackConditions.size());
            assertEquals("vampirism:weak_human_heart_loot_enabled",
                    fallbackConditions.get(0).getAsJsonObject().get("condition").getAsString(),
                    "config gate must precede fallback RNG");
            JsonObject fallback = fallbackConditions.get(1).getAsJsonObject();
            assertEquals("minecraft:random_chance", fallback.get("condition").getAsString());
            assertEquals(0.70, fallback.get("chance").getAsDouble());

            JsonObject accessories = pools.get(1).getAsJsonObject();
            assertEquals(1.0, accessories.get("rolls").getAsDouble());
            assertEquals(0.0, accessories.get("bonus_rolls").getAsDouble());
            JsonObject accessoryRoll = accessories.getAsJsonArray("conditions").get(0).getAsJsonObject();
            assertEquals("minecraft:random_chance_with_looting", accessoryRoll.get("condition").getAsString());
            assertEquals(0.05, accessoryRoll.get("chance").getAsDouble());
            assertEquals(0.02, accessoryRoll.get("looting_multiplier").getAsDouble());
            JsonArray accessoryEntries = accessories.getAsJsonArray("entries");
            assertEquals(3, accessoryEntries.size());
            if (previousAccessoryPool != null) assertEquals(previousAccessoryPool, accessoryEntries);
            previousAccessoryPool = accessoryEntries;
        }
    }

    @Test
    void noOtherBuiltinDataLootTablesIntroduceHeartDrops() throws Exception {
        Set<String> matching = new HashSet<>();
        try (var files = Files.walk(DATA)) {
            for (Path file : files.filter(Files::isRegularFile).filter(p -> p.toString().contains("/loot_tables/")).toList()) {
                String text = Files.readString(file);
                if (text.contains("\"" + NORMAL + "\"") || text.contains("\"" + WEAK + "\"")) {
                    matching.add(DATA.relativize(file).toString().replace('\\', '/'));
                }
            }
        }
        // Chest additions are exclusively event-appended, without overriding data tables.
        assertEquals(Set.of("vampirism/loot_tables/entities/hunter.json",
                "vampirism/loot_tables/entities/hunter_imob.json"), matching);
    }

    @Test
    void chestAllowlistIsExactAndNotATableNameSubstring() {
        Set<ResourceLocation> approved = Set.of(
                new ResourceLocation("minecraft:chests/simple_dungeon"),
                new ResourceLocation("minecraft:chests/abandoned_mineshaft"),
                new ResourceLocation("vampirism:chests/dungeon/vampire_dungeon"),
                new ResourceLocation("vampirism:chests/crypt"),
                new ResourceLocation("vampirism:chests/vampire_hut"));
        for (ResourceLocation id : approved) assertTrue(ModLootTables.isWeakHeartChest(id), id.toString());
        for (String id : List.of("other:chests/simple_dungeon", "minecraft:chests/shipwreck_treasure",
                "minecraft:chests/jungle_temple", "minecraft:chests/stronghold_corridor",
                "vampirism:chests/vampire_altar", "vampirism:chests/hunter_outpost_tent",
                "vampirism:entities/advanced_hunter", "vampirism:chests/dungeon/vampire_dungeon_bonus")) {
            assertFalse(ModLootTables.isWeakHeartChest(new ResourceLocation(id)), id);
        }
    }
}
