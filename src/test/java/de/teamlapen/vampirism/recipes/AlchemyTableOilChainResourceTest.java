package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;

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

class AlchemyTableOilChainResourceTest {
    private static final Path RECIPE_DIR = Path.of("src/main/resources/data/vampirism/recipes/alchemy_table");
    private static final Set<String> EXPECTED_RECIPES = Set.of(
            "evasion_oil", "fire_resistance_oil", "healing_oil", "invisibility_oil", "jump_oil",
            "luck_oil", "night_vision_oil", "plant_oil", "poison_oil", "regeneration_oil",
            "slow_falling_oil", "slowness_oil", "smelt_oil", "strength_oil", "swiftness_oil",
            "teleport_oil", "vampire_blood_oil", "water_breathing_oil", "weakness_oil");

    @BeforeAll
    static void bootstrapVanillaRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void allOilRecipeJsonOptionsAreAcceptedByTheProductionMatcher() throws IOException {
        Set<String> actualIds = new HashSet<>();
        try (Stream<Path> files = Files.list(RECIPE_DIR)) {
            for (Path file : files.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".json")).toList()) {
                String id = file.getFileName().toString().replaceFirst("\\.json$", "");
                actualIds.add(id);
                JsonObject json = read(file);

                assertEquals("vampirism:alchemical_table", json.get("type").getAsString(), id);
                assertTrue(json.getAsJsonArray("skill").isEmpty(), id);
                assertEquals("vampirism:oil_bottle", json.getAsJsonObject("result").get("item").getAsString(), id);
                assertEquals("vampirism:" + id.substring(0, id.length() - "_oil".length()),
                        json.getAsJsonObject("result").getAsJsonObject("nbt").get("oil").getAsString(), id);

            }
        }
        assertEquals(EXPECTED_RECIPES, actualIds);
    }

    @Test
    void advancedBloodOilRequiresThePlantOilNbtAndDownstreamOilRequiresBloodOilNbt() throws IOException {
        JsonObject plantOil = read(RECIPE_DIR.resolve("plant_oil.json"));
        assertEquals("minecraft:wheat_seeds", plantOil.getAsJsonObject("input").get("item").getAsString());
        assertEquals("minecraft:glass_bottle", plantOil.getAsJsonObject("ingredient").get("item").getAsString());

        JsonObject bloodOil = read(RECIPE_DIR.resolve("vampire_blood_oil.json"));
        assertEquals("vampirism:vampire_blood_bottle", bloodOil.getAsJsonObject("input").get("item").getAsString());
        assertEquals("vampirism:oil_bottle", bloodOil.getAsJsonObject("ingredient").get("item").getAsString());
        assertEquals("vampirism:plant", bloodOil.getAsJsonObject("ingredient").getAsJsonObject("nbt").get("oil").getAsString());
        assertEquals("vampirism:vampire_blood", bloodOil.getAsJsonObject("result").getAsJsonObject("nbt").get("oil").getAsString());

        JsonObject strengthOil = read(RECIPE_DIR.resolve("strength_oil.json"));
        AlchemyTableRecipe.IngredientMatcher strengthInput =
                AlchemyTableRecipe.IngredientMatcher.fromJson(strengthOil.getAsJsonObject("input"));
        ItemStack validPotion = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.STRENGTH);
        assertTrue(strengthInput.test(validPotion));
        ItemStack wrongPotion = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
        assertFalse(strengthInput.test(wrongPotion));

        JsonObject strengthIngredient = strengthOil.getAsJsonObject("ingredient");
        assertEquals("vampirism:oil_bottle", strengthIngredient.get("item").getAsString());
        assertEquals("vampirism:vampire_blood", strengthIngredient.getAsJsonObject("nbt").get("oil").getAsString());

        AlchemyTableRecipe.IngredientMatcher plantInput =
                AlchemyTableRecipe.IngredientMatcher.fromJson(plantOil.getAsJsonObject("input"));
        assertTrue(plantInput.test(new ItemStack(Items.WHEAT_SEEDS)));
        assertFalse(plantInput.test(new ItemStack(Items.PUMPKIN_SEEDS)));
        AlchemyTableRecipe.IngredientMatcher plantBottle =
                AlchemyTableRecipe.IngredientMatcher.fromJson(plantOil.getAsJsonObject("ingredient"));
        assertTrue(plantBottle.test(new ItemStack(Items.GLASS_BOTTLE)));
    }

    private static JsonObject read(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
