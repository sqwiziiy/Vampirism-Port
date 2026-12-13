package de.teamlapen.vampirism.inventory;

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

class WeaponTableRecipeBookResourceTest {

    private static final Path ROOT = Path.of("src/main/resources");
    private static final Path RECIPES = ROOT.resolve("data/vampirism/recipes/weapontable");
    private static final Path ADVANCEMENTS = ROOT.resolve("data/vampirism/advancements/recipes/combat/weapontable");
    private static final Set<String> EXPECTED_IDS = Set.of(
            "armor_of_swiftness_chest_enhanced", "armor_of_swiftness_chest_normal",
            "armor_of_swiftness_feet_enhanced", "armor_of_swiftness_feet_normal",
            "armor_of_swiftness_head_enhanced", "armor_of_swiftness_head_normal",
            "armor_of_swiftness_legs_enhanced", "armor_of_swiftness_legs_normal",
            "basic_crossbow", "basic_double_crossbow", "basic_tech_crossbow",
            "crossbow_arrow_spitfire", "crossbow_arrow_teleport", "crossbow_arrow_vampire_killer",
            "crucifix_enhanced", "crucifix_ultimate", "enhanced_crossbow", "enhanced_double_crossbow",
            "enhanced_tech_crossbow", "hunter_axe_enhanced", "hunter_axe_normal",
            "hunter_coat_chest_enhanced", "hunter_coat_chest_normal", "hunter_coat_feet_enhanced",
            "hunter_coat_feet_normal", "hunter_coat_head_enhanced", "hunter_coat_head_normal",
            "hunter_coat_legs_enhanced", "hunter_coat_legs_normal", "hunter_hat_head_0",
            "hunter_hat_head_1", "pitchfork", "tech_crossbow_ammo_package");

    @Test
    void weaponTableRecipeIdsTypesAndBookCategoriesRemainScoped() throws IOException {
        Set<String> actualIds = new HashSet<>();
        int shaped = 0;
        int shapeless = 0;
        try (Stream<Path> files = Files.list(RECIPES)) {
            for (Path file : files.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".json")).toList()) {
                JsonObject recipe = read(file);
                String id = file.getFileName().toString().replaceFirst("\\.json$", "");
                actualIds.add(id);
                String type = recipe.get("type").getAsString();
                if ("vampirism:shaped_crafting_weapontable".equals(type)) {
                    shaped++;
                } else if ("vampirism:shapeless_crafting_weapontable".equals(type)) {
                    shapeless++;
                } else {
                    throw new AssertionError("Unrelated recipe type in Weapon Table folder: " + id + " / " + type);
                }
                assertEquals("equipment", recipe.get("category").getAsString(), id);
                assertTrue(!recipe.has("group") || recipe.get("group").getAsString().isEmpty(), id);
            }
        }
        assertEquals(EXPECTED_IDS, actualIds);
        assertEquals(31, shaped);
        assertEquals(2, shapeless);

        Set<String> advancementIds = new HashSet<>();
        try (Stream<Path> files = Files.list(ADVANCEMENTS)) {
            for (Path file : files.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".json")).toList()) {
                JsonObject advancement = read(file);
                String id = file.getFileName().toString().replaceFirst("\\.json$", "");
                advancementIds.add(id);
                assertEquals("minecraft:recipes/root", advancement.get("parent").getAsString(), id);

                JsonObject criteria = advancement.getAsJsonObject("criteria");
                assertEquals("vampirism:skill_unlocked", criteria.getAsJsonObject("has_skill").get("trigger").getAsString(), id);
                assertTrue(criteria.getAsJsonObject("has_skill").getAsJsonObject("conditions").has("skill"), id);
                assertEquals("minecraft:recipe_unlocked", criteria.getAsJsonObject("has_the_recipe").get("trigger").getAsString(), id);
                assertEquals("vampirism:weapontable/" + id,
                        criteria.getAsJsonObject("has_the_recipe").getAsJsonObject("conditions").get("recipe").getAsString(), id);

                assertEquals(1, advancement.getAsJsonArray("requirements").size(), id);
                Set<String> requirementGroup = new HashSet<>();
                advancement.getAsJsonArray("requirements").get(0).getAsJsonArray()
                        .forEach(element -> requirementGroup.add(element.getAsString()));
                assertTrue(requirementGroup.containsAll(Set.of("has_skill", "has_the_recipe")), id);

                var recipeRewards = advancement.getAsJsonObject("rewards").getAsJsonArray("recipes");
                assertEquals(1, recipeRewards.size(), id);
                assertEquals("vampirism:weapontable/" + id, recipeRewards.get(0).getAsString(), id);
            }
        }
        assertEquals(EXPECTED_IDS, advancementIds);

        JsonObject commonMixins = read(ROOT.resolve("vampirism_port.mixins.json"));
        JsonObject clientMixins = read(ROOT.resolve("vampirism_port_client.mixins.json"));
        JsonObject recipeBookMixins = read(ROOT.resolve("vampirism_port_recipebook.mixins.json"));
        JsonObject mod = read(ROOT.resolve("fabric.mod.json"));
        assertFalse(commonMixins.has("client"), "common config must not point client classes at the main refmap");
        assertEquals("client-vampirism-port-refmap.json", clientMixins.get("refmap").getAsString());
        assertTrue(clientMixins.getAsJsonArray("client").toString().contains("LivingEntityRendererMixin"));
        assertEquals("client-vampirism-port-refmap.json", recipeBookMixins.get("refmap").getAsString());
        assertEquals("client.ClientRecipeBookWeaponTableMixin",
                recipeBookMixins.getAsJsonArray("client").get(0).getAsString());
        assertTrue(mod.getAsJsonArray("mixins").toString().contains("vampirism_port_recipebook.mixins.json"));
    }

    @Test
    void missingSkillsLocaleKeyExistsInEnglishAndRussianWithoutArguments() throws IOException {
        JsonObject en = read(ROOT.resolve("assets/vampirism/lang/en_us.json"));
        JsonObject ru = read(ROOT.resolve("assets/vampirism/lang/ru_ru.json"));
        String key = "gui.vampirism.weapon_table.missing_skills";
        assertTrue(en.has(key));
        assertTrue(ru.has(key));
        assertFalse(en.get(key).getAsString().contains("%s"));
        assertFalse(ru.get(key).getAsString().contains("%s"));
    }

    private static JsonObject read(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
