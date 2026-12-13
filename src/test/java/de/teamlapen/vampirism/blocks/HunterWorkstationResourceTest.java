package de.teamlapen.vampirism.blocks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HunterWorkstationResourceTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path DATA = RESOURCES.resolve("data");
    private static final Path ASSETS = RESOURCES.resolve("assets");

    @Test
    void weaponTableAdvancementUsesItsFabricRecipeTagAndPreservesTheUnlock() throws IOException {
        JsonObject advancement = read("data/vampirism/advancements/recipes/decorations/hunter/weapon_table.json");
        assertEquals("c:ingots/iron", inventoryTag(advancement, "has_iron_ingot"));
        assertEquals("vampirism:hunter/weapon_table", recipeReward(advancement));
        assertTrue(Files.isRegularFile(DATA.resolve("vampirism/recipes/hunter/weapon_table.json")));
        assertEquals("c:ingots/iron", read("data/vampirism/recipes/hunter/weapon_table.json")
                .getAsJsonObject("key").getAsJsonObject("Y").get("tag").getAsString());
        assertTrue(tagContains("data/c/tags/items/ingots/iron.json", "minecraft:iron_ingot"));
    }

    @Test
    void normalDiffuserAdvancementUsesItsFabricRecipeTagAndPreservesTheUnlock() throws IOException {
        JsonObject advancement = read("data/vampirism/advancements/recipes/decorations/hunter/garlic_diffuser_normal.json");
        assertEquals("c:gems/diamond", inventoryTag(advancement, "has_diamond"));
        assertEquals("vampirism:hunter/garlic_diffuser_normal", recipeReward(advancement));
        assertTrue(Files.isRegularFile(DATA.resolve("vampirism/recipes/hunter/garlic_diffuser_normal.json")));
        assertEquals("c:gems/diamond", read("data/vampirism/recipes/hunter/garlic_diffuser_normal.json")
                .getAsJsonObject("key").getAsJsonObject("Y").get("tag").getAsString());
        assertTrue(tagContains("data/c/tags/items/gems/diamond.json", "minecraft:diamond"));
    }

    @Test
    void allThirtyThreeWeaponTableRecipesRemainRegistered() throws IOException {
        long count;
        try (Stream<Path> files = Files.walk(DATA.resolve("vampirism/recipes"))) {
            count = files.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".json"))
                    .map(path -> {
                        try (Reader reader = Files.newBufferedReader(path)) {
                            return JsonParser.parseReader(reader).getAsJsonObject();
                        } catch (IOException exception) {
                            throw new java.io.UncheckedIOException(exception);
                        }
                    })
                    .filter(recipe -> recipe.has("type"))
                    .filter(recipe -> {
                        String type = recipe.get("type").getAsString();
                        return type.equals("vampirism:shaped_crafting_weapontable")
                                || type.equals("vampirism:shapeless_crafting_weapontable");
                    })
                    .count();
        }
        assertEquals(33, count);
    }

    @Test
    void cursedBarkParticleAliasesResolveToTheExistingTextureWithoutAddingGeometry() throws IOException {
        JsonObject diagonalState = read("assets/vampirism/blockstates/diagonal_cursed_bark.json");
        assertEquals("vampirism:block/cursed_bark_empty",
                diagonalState.getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString());
        JsonObject emptyModel = model("vampirism:block/cursed_bark_empty");
        assertFalse(emptyModel.has("elements"), "The diagonal model stays empty");

        Set<String> directModels = new HashSet<>();
        JsonArray multipart = read("assets/vampirism/blockstates/direct_cursed_bark.json").getAsJsonArray("multipart");
        for (JsonElement part : multipart) {
            directModels.add(part.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());
        }

        Set<String> allModels = new HashSet<>(directModels);
        allModels.add("vampirism:block/cursed_bark_empty");
        for (String modelId : allModels) {
            assertEquals("vampirism:block/cursed_bark", resolveParticle(modelId), modelId);
        }
    }

    @Test
    void weaponTableCraftSoundHasRegisteredEventAndPackagedForgeAsset() throws IOException {
        JsonObject sounds = read("assets/vampirism/sounds.json");
        JsonObject event = sounds.getAsJsonObject("block.weapon_table_crafting");
        assertTrue(event != null, "SoundEvent registration must have a sounds.json entry");
        JsonElement sound = event.getAsJsonArray("sounds").get(0);
        String soundPath = sound.isJsonObject() ? sound.getAsJsonObject().get("name").getAsString() : sound.getAsString();
        assertEquals("minecraft:block.smithing_table.use", soundPath);
        assertTrue(sound.isJsonObject());
        assertEquals("event", sound.getAsJsonObject().get("type").getAsString());
        assertTrue(sound.getAsJsonObject().get("stream").getAsBoolean());
        assertFalse(Files.exists(ASSETS.resolve("vampirism/sounds/reserved/block/weapon_table_crafting.ogg")));
    }

    private static String inventoryTag(JsonObject advancement, String criterionName) {
        return advancement.getAsJsonObject("criteria").getAsJsonObject(criterionName)
                .getAsJsonObject("conditions").getAsJsonArray("items").get(0)
                .getAsJsonObject().get("tag").getAsString();
    }

    private static String recipeReward(JsonObject advancement) {
        return advancement.getAsJsonObject("rewards").getAsJsonArray("recipes").get(0).getAsString();
    }

    private static boolean tagContains(String relative, String itemId) throws IOException {
        JsonArray values = read(relative).getAsJsonArray("values");
        for (JsonElement value : values) {
            if (value.isJsonPrimitive() && itemId.equals(value.getAsString())) {
                return true;
            }
        }
        return false;
    }

    private static String resolveParticle(String modelId) throws IOException {
        JsonObject textures = model(modelId).getAsJsonObject("textures");
        String value = textures.get("particle").getAsString();
        Set<String> seen = new HashSet<>();
        while (value.startsWith("#")) {
            assertTrue(seen.add(value), "Texture alias loop at " + modelId + " / " + value);
            value = textures.get(value.substring(1)).getAsString();
        }
        String[] resource = value.split(":", 2);
        assertEquals(2, resource.length, "Texture resource must have a namespace: " + value);
        Path texture = ASSETS.resolve(resource[0]).resolve("textures").resolve(resource[1] + ".png");
        assertTrue(Files.isRegularFile(texture), "Missing particle texture for " + modelId + ": " + texture);
        return value;
    }

    private static JsonObject model(String modelId) throws IOException {
        String[] resource = modelId.split(":", 2);
        assertEquals(2, resource.length, "Model resource must have a namespace: " + modelId);
        return read("assets/" + resource[0] + "/models/" + resource[1] + ".json");
    }

    private static JsonObject read(String relative) throws IOException {
        Path path = RESOURCES.resolve(relative);
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
