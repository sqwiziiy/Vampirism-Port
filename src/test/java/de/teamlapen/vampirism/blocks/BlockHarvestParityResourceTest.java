package de.teamlapen.vampirism.blocks;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class BlockHarvestParityResourceTest {
    private static final String MOD_BLOCKS = "src/main/java/de/teamlapen/vampirism/core/ModBlocks.java";
    private static final String NO_LOOT_ROOT = "data/vampirism/loot_tables/blocks/";

    @Test
    void registryDerivedManifestCoversEveryProductionBlockRegistration() throws Exception {
        JsonObject manifest = manifest();
        String source = Files.readString(Path.of(MOD_BLOCKS));
        Set<String> registered = new HashSet<>();
        collect(registered, source, Pattern.compile("registerBlock\\(\"([a-z0-9_]+)\""));
        collect(registered, source, Pattern.compile("registerCoffin\\(\"([a-z0-9_]+)\""));
        collect(registered, source, Pattern.compile("(?:emptyStandingCandle|emptyWallCandle|mountedCandle|wallMountedCandle)\\(\"([a-z0-9_]+)\""));
        collect(registered, source, Pattern.compile("=\\s*Registry\\.register\\(\\s*BuiltInRegistries\\.BLOCK,\\s*new ResourceLocation\\(\"vampirism\",\\s*\"([a-z0-9_]+)\"", Pattern.DOTALL));

        Set<String> expected = stringSet(manifest.getAsJsonArray("fabric_registered_ids"));
        assertEquals(194, expected.size(), "registry snapshot must retain all audited Fabric block IDs");
        assertEquals(expected, registered, "manifest must be independently checked against registration call sites");
        assertTrue(stringSet(manifest.getAsJsonArray("forge_only_ids")).isEmpty());
        assertEquals(Set.of("vampirism:armor_rack", "vampirism:blood", "vampirism:dark_stone_iron_bars",
                "vampirism:dark_stone_iron_bars_gate", "vampirism:impure_blood", "vampirism:weapon_rack"),
                stringSet(manifest.getAsJsonArray("fabric_only_ids")));
    }

    @Test
    void productionBlockTagsMatchForgeDerivedMembershipsWithoutReplacingVanilla() throws Exception {
        JsonObject manifest = manifest();
        JsonObject tags = manifest.getAsJsonObject("tool_tag_additions");
        Set<String> registered = stringSet(manifest.getAsJsonArray("fabric_registered_ids"));
        for (String tag : tags.keySet()) {
            String path = "data/minecraft/tags/blocks/" + tag + ".json";
            JsonObject actual = resource(path);
            assertFalse(actual.has("replace") && actual.get("replace").getAsBoolean(), path);
            JsonArray values = actual.getAsJsonArray("values");
            Set<String> actualIds = new HashSet<>();
            for (int i = 0; i < values.size(); i++) {
                String id = values.get(i).getAsString();
                assertTrue(id.startsWith("vampirism:"), "only audited Vampirism IDs may be added: " + id);
                assertFalse(id.startsWith("#"), "new entries are direct to avoid unresolved nested tags: " + id);
                assertTrue(registered.contains(id), "tag entry must resolve to a registered block: " + id);
                assertTrue(actualIds.add(id), "duplicate block tag member: " + id);
            }
            assertEquals(stringSet(tags.getAsJsonArray(tag)), actualIds, path);
        }
        Set<String> stone = stringSet(tags.getAsJsonArray("needs_stone_tool"));
        Set<String> iron = stringSet(tags.getAsJsonArray("needs_iron_tool"));
        Set<String> diamond = stringSet(tags.getAsJsonArray("needs_diamond_tool"));
        Set<String> intentionalOverlap = stringSet(manifest.getAsJsonArray("intentional_tier_overlap"));
        assertTierOverlap(stone, iron, Set.of());
        assertTierOverlap(stone, diamond, Set.of());
        assertTierOverlap(iron, diamond, intentionalOverlap);
    }

    @Test
    void noLootAndInheritedAliasCasesRemainDistinct() throws Exception {
        JsonObject manifest = manifest();
        JsonObject noLoot = manifest.getAsJsonObject("no_loot_table");
        Set<String> noLootIds = stringSet(noLoot.getAsJsonArray("explicit_no_loot_table_ids"));
        noLootIds.addAll(stringSet(noLoot.getAsJsonArray("fabric_only_no_block_item_ids")));
        assertEquals(11, noLootIds.size());
        for (String id : noLootIds) {
            String path = NO_LOOT_ROOT + id.substring("vampirism:".length()) + ".json";
            assertNull(getClass().getClassLoader().getResource(path), path);
        }

        JsonObject aliases = manifest.getAsJsonObject("inherited_loot_aliases");
        assertEquals(22, aliases.size());
        String source = Files.readString(Path.of(MOD_BLOCKS));
        for (String aliasId : aliases.keySet()) {
            String alias = aliasId.substring("vampirism:".length());
            String targetId = aliases.get(aliasId).getAsString();
            String target = targetId.substring("vampirism:".length());
            if (alias.startsWith("wall_candle_stick")) {
                JsonObject aliasLoot = resource(NO_LOOT_ROOT + alias + ".json");
                JsonObject targetLoot = resource(NO_LOOT_ROOT + target + ".json");
                aliasLoot.remove("random_sequence");
                targetLoot.remove("random_sequence");
                assertEquals(targetLoot, aliasLoot, alias + " must preserve its standing-candle loot behavior");
            } else {
                String path = NO_LOOT_ROOT + alias + ".json";
                assertNull(getClass().getClassLoader().getResource(path), path);
                String targetField = target.toUpperCase();
                assertTrue(registrationExpression(source, alias).contains(".dropsLike(" + targetField + ")"), alias);
            }
        }

        String weaponTable = lineContaining(source, "registerBlock(\"weapon_table\"");
        assertTrue(weaponTable.contains("strength(3.0F)"), weaponTable);
        assertFalse(weaponTable.contains("requiresCorrectToolForDrops"), weaponTable);
        String cauldron = lineContaining(source, "registerBlock(\"alchemical_cauldron\"");
        assertTrue(cauldron.contains("strength(4.0F)"), cauldron);
        assertFalse(cauldron.contains("requiresCorrectToolForDrops"), cauldron);
        String graveCage = lineContaining(source, "registerBlock(\"grave_cage\"");
        assertTrue(graveCage.contains("strength(6.0F, 8.0F)") && graveCage.contains("requiresCorrectToolForDrops"), graveCage);
        String alchemyTable = lineContaining(source, "registerBlock(\"alchemy_table\"");
        assertTrue(alchemyTable.contains("strength(0.5F)") && alchemyTable.contains("MapColor.METAL"), alchemyTable);
        assertTrue(source.contains("return BlockBehaviour.Properties.copy(Blocks.STONE).noOcclusion();"),
                "stoneProps preserves the Forge tool gate for the alchemy table");

        String totemBase = Files.readString(Path.of("src/main/java/de/teamlapen/vampirism/blocks/TotemBaseBlock.java"));
        assertTrue(totemBase.contains("TotemBreakPolicy.shouldDropUpperPart"));
        String totemEntity = Files.readString(Path.of("src/main/java/de/teamlapen/vampirism/blockentity/TotemBlockEntity.java"));
        assertTrue(totemEntity.contains("TotemRemovalPolicy.canRemove"));

        String config = Files.readString(Path.of("src/main/java/de/teamlapen/vampirism/config/VampirismConfig.java"));
        assertTrue(config.contains("sunscreenBeaconMineable=false"));
        assertTrue(config.contains("readServerBoolean(properties, \"sunscreenBeaconMineable\", configPath, false)"));
    }

    private static String registrationExpression(String source, String blockId) {
        String marker = "registerBlock(\"" + blockId + "\"";
        int start = source.indexOf(marker);
        assertTrue(start >= 0, marker);
        int end = source.indexOf(';', start);
        assertTrue(end > start, marker);
        return source.substring(start, end);
    }

    private static String lineContaining(String source, String needle) {
        return source.lines().filter(line -> line.contains(needle)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing source line containing " + needle));
    }

    private static JsonObject manifest() throws Exception {
        try (InputStream stream = BlockHarvestParityResourceTest.class.getResourceAsStream("/f35/block-harvest-manifest.json")) {
            assertNotNull(stream);
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    private static JsonObject resource(String path) throws Exception {
        try (InputStream stream = BlockHarvestParityResourceTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream, path);
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    private static void assertTierOverlap(Set<String> first, Set<String> second, Set<String> expected) {
        Set<String> overlap = new HashSet<>(first);
        overlap.retainAll(second);
        assertEquals(expected, overlap, "unexpected overlap between required tool-tier tags");
    }

    private static Set<String> stringSet(JsonArray values) {
        Set<String> result = new HashSet<>();
        for (int i = 0; i < values.size(); i++) {
            assertTrue(result.add(values.get(i).getAsString()), "duplicate manifest member");
        }
        return result;
    }

    private static void collect(Set<String> target, String source, Pattern pattern) {
        Matcher matcher = pattern.matcher(source);
        while (matcher.find()) {
            target.add("vampirism:" + matcher.group(1));
        }
    }
}
