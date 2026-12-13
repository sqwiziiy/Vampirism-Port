package de.teamlapen.vampirism.advancements;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdvancementResourceIntegrityTest {
    private static final Path DATA = Path.of("src/main/resources/data/vampirism");
    private static final Path ADVANCEMENTS = DATA.resolve("advancements");
    private static final Set<String> FORGE_CUSTOM_TRIGGERS = Set.of(
            "vampirism:cured_vampire_villager",
            "vampirism:faction",
            "vampirism:hunter_action",
            "vampirism:minion_tasks",
            "vampirism:mother_win",
            "vampirism:skill_unlocked",
            "vampirism:vampire_action"
    );
    private static final Set<String> FORGE_RECIPES_WITHOUT_ADVANCEMENT = Set.of(
            "vampirism:applicable_oil",
            "vampirism:clean_oil",
            "vampirism:vampire/blood_bottle"
    );

    @Test
    void gameplayAdvancementsHaveValidCriteriaAndParents() throws IOException {
        Map<String, JsonObject> gameplay = new HashMap<>();
        Set<String> usedCustomTriggers = new HashSet<>();

        for (Path file : jsonFiles(ADVANCEMENTS)) {
            String relative = ADVANCEMENTS.relativize(file).toString().replace('\\', '/');
            JsonObject advancement = readObject(file);
            if (!relative.startsWith("recipes/")) gameplay.put(relative, advancement);
            assertTrue(advancement.has("criteria"), relative + " has no criteria object");
            assertFalse(advancement.getAsJsonObject("criteria").entrySet().isEmpty(), relative + " has no criteria");

            for (Map.Entry<String, JsonElement> criterion : advancement.getAsJsonObject("criteria").entrySet()) {
                assertTrue(criterion.getValue().isJsonObject(), relative + " criterion " + criterion.getKey() + " is not an object");
                JsonObject criterionObject = criterion.getValue().getAsJsonObject();
                assertTrue(criterionObject.has("trigger"), relative + " criterion " + criterion.getKey() + " has no trigger");
                String trigger = criterionObject.get("trigger").getAsString();
                if (trigger.startsWith("vampirism:")) usedCustomTriggers.add(trigger);
            }

            if (!relative.startsWith("recipes/") && advancement.has("parent")) {
                String parent = advancement.get("parent").getAsString();
                if (parent.startsWith("vampirism:")) {
                    String parentPath = parent.substring("vampirism:".length()) + ".json";
                    assertTrue(gameplayOrResourceExists(parentPath, gameplay), relative + " has missing parent " + parent);
                }
            }
        }

        assertEquals(31, gameplay.size(), "The pinned Forge 1.20.1 gameplay advancement inventory is 31 files");
        assertEquals(FORGE_CUSTOM_TRIGGERS, usedCustomTriggers, "Advancement resources must cover the pinned Forge custom trigger families");

        for (Map.Entry<String, JsonObject> entry : gameplay.entrySet()) {
            JsonObject advancement = entry.getValue();
            if (!advancement.has("parent")) continue;
            String parent = advancement.get("parent").getAsString();
            if (parent.startsWith("vampirism:")) {
                String parentPath = parent.substring("vampirism:".length()) + ".json";
                assertTrue(Files.isRegularFile(ADVANCEMENTS.resolve(parentPath)), entry.getKey() + " has missing parent " + parent);
            }
        }
    }

    @Test
    void minionLordCriterionUsesTheForgeNullFactionContract() throws IOException {
        JsonObject advancement = readObject(ADVANCEMENTS.resolve("minion/become_lord.json"));
        JsonObject criterion = advancement.getAsJsonObject("criteria").getAsJsonObject("level");
        JsonObject conditions = criterion.getAsJsonObject("conditions");

        assertEquals("vampirism:faction", criterion.get("trigger").getAsString());
        assertEquals("LORD", conditions.get("type").getAsString());
        assertEquals("null", conditions.get("faction").getAsString());
        assertEquals(1, conditions.get("level").getAsInt());
    }

    @Test
    void recipeAdvancementRewardsResolveToUniqueRecipes() throws IOException {
        Path recipeAdvancements = ADVANCEMENTS.resolve("recipes");
        Path recipes = DATA.resolve("recipes");
        Set<String> recipeIds = new HashSet<>();
        for (Path file : jsonFiles(recipes)) {
            recipeIds.add("vampirism:" + recipes.relativize(file).toString().replace('\\', '/').replaceFirst("\\.json$", ""));
        }

        Map<String, String> rewardedBy = new HashMap<>();
        for (Path file : jsonFiles(recipeAdvancements)) {
            JsonObject advancement = readObject(file);
            assertTrue(advancement.has("rewards"), file + " has no rewards");
            JsonElement recipesElement = advancement.getAsJsonObject("rewards").get("recipes");
            assertTrue(recipesElement != null, file + " has no recipe reward");
            for (String recipeId : readStringList(recipesElement)) {
                assertTrue(recipeIds.contains(recipeId), file + " rewards missing recipe " + recipeId);
                assertFalse(rewardedBy.containsKey(recipeId), "Duplicate recipe advancement reward " + recipeId);
                rewardedBy.put(recipeId, file.toString());
            }
        }

        assertEquals(FORGE_RECIPES_WITHOUT_ADVANCEMENT, difference(recipeIds, rewardedBy.keySet()),
                "Only the local recipes without a Forge advancement should remain without an unlock advancement");
    }

    private static Set<String> difference(Set<String> left, Set<String> right) {
        Set<String> difference = new HashSet<>(left);
        difference.removeAll(right);
        return difference;
    }

    private static boolean gameplayOrResourceExists(String parentPath, Map<String, JsonObject> loaded) {
        return loaded.containsKey(parentPath) || Files.isRegularFile(ADVANCEMENTS.resolve(parentPath));
    }

    private static JsonObject readObject(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static Set<Path> jsonFiles(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".json")).collect(java.util.stream.Collectors.toSet());
        }
    }

    private static Set<String> readStringList(JsonElement element) {
        Set<String> result = new HashSet<>();
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement value : array) result.add(value.getAsString());
        } else {
            result.add(element.getAsString());
        }
        return result;
    }
}
