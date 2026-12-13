package de.teamlapen.vampirism.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.teamlapen.vampirism.core.VampirismRecipeConditions;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class UmbrellaRecipeAdvancementParityTest {
    @AfterEach
    void resetCommonConfig() {
        VampirismConfig.COMMON.umbrella.reset();
        VampirismConfig.COMMON.autoConvertGlassBottles.reset();
    }

    @Test
    void advancementMatchesForgeRecipeDiscoveryContractAndIsConditionallyLoaded() throws IOException {
        JsonObject advancement;
        try (var stream = getClass().getClassLoader().getResourceAsStream(
                "data/vampirism/advancements/recipes/misc/general/umbrella.json")) {
            assertTrue(stream != null, "umbrella recipe-book advancement resource must be packaged");
            advancement = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }

        JsonArray conditions = advancement.getAsJsonArray("fabric:load_conditions");
        assertEquals(1, conditions.size());
        assertEquals("vampirism:config", conditions.get(0).getAsJsonObject().get("condition").getAsString());
        assertEquals("umbrella", conditions.get(0).getAsJsonObject().get("option").getAsString());
        assertTrue(advancement.getAsJsonObject("criteria").has("has_wool"));
        assertEquals("minecraft:inventory_changed",
                advancement.getAsJsonObject("criteria").getAsJsonObject("has_wool").get("trigger").getAsString());
        assertEquals("minecraft:wool", advancement.getAsJsonObject("criteria").getAsJsonObject("has_wool")
                .getAsJsonObject("conditions").getAsJsonArray("items").get(0).getAsJsonObject().get("tag").getAsString());
        assertEquals("vampirism:general/umbrella", advancement.getAsJsonObject("criteria").getAsJsonObject("has_the_recipe")
                .getAsJsonObject("conditions").get("recipe").getAsString());
        assertEquals("vampirism:general/umbrella", advancement.getAsJsonObject("rewards").getAsJsonArray("recipes")
                .get(0).getAsString());
        JsonArray alternatives = advancement.getAsJsonArray("requirements").get(0).getAsJsonArray();
        assertEquals(2, alternatives.size());
        assertEquals("has_wool", alternatives.get(0).getAsString());
        assertEquals("has_the_recipe", alternatives.get(1).getAsString());
    }

    @Test
    void recipeAndAdvancementConditionsReadBothCommonConfigValues() throws IOException {
        VampirismRecipeConditions.register();
        JsonObject advancement = readJson("data/vampirism/advancements/recipes/misc/general/umbrella.json");
        JsonObject bottleRecipe = readJson("data/vampirism/recipes/vampire/blood_bottle.json");

        VampirismConfig.COMMON.umbrella.set(false);
        assertFalse(ResourceConditions.objectMatchesConditions(advancement), "disabled umbrella omits its recipe discovery advancement");
        VampirismConfig.COMMON.umbrella.set(true);
        assertTrue(ResourceConditions.objectMatchesConditions(advancement), "enabled umbrella includes its recipe discovery advancement");

        VampirismConfig.COMMON.autoConvertGlassBottles.set(true);
        assertFalse(ResourceConditions.objectMatchesConditions(bottleRecipe), "automatic bottle conversion suppresses explicit crafting");
        VampirismConfig.COMMON.autoConvertGlassBottles.set(false);
        assertTrue(ResourceConditions.objectMatchesConditions(bottleRecipe), "disabled automatic conversion enables explicit crafting");
    }

    private JsonObject readJson(String resource) throws IOException {
        try (var stream = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertTrue(stream != null, "resource must be packaged: " + resource);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
