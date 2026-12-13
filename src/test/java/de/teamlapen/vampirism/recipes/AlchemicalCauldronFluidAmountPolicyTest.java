package de.teamlapen.vampirism.recipes;

import com.google.gson.JsonParseException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlchemicalCauldronFluidAmountPolicyTest {
    @Test
    void parsesForgeDefaultAndExplicitMillibucketAmounts() {
        assertEquals(1, AlchemicalCauldronFluidAmountPolicy.parseMillibuckets(
                JsonParser.parseString("{\"fluid\":\"minecraft:water\"}").getAsJsonObject()));
        assertEquals(99, AlchemicalCauldronFluidAmountPolicy.parseMillibuckets(
                JsonParser.parseString("{\"fluid\":\"minecraft:water\",\"amount\":99}").getAsJsonObject()));
        assertEquals(81, AlchemicalCauldronFluidAmountPolicy.toDroplets(1));
        assertEquals(8_019, AlchemicalCauldronFluidAmountPolicy.toDroplets(99));
        assertEquals((long) Integer.MAX_VALUE * 81L,
                AlchemicalCauldronFluidAmountPolicy.toDroplets(Integer.MAX_VALUE));
    }

    @Test
    void shippedPureSaltRecipeUsesTheForgeDefaultAndNetworkCodecCarriesFluidIdentityAndAmount() throws IOException {
        JsonObject pureSalt;
        try (var reader = Files.newBufferedReader(Path.of(
                "src/main/resources/data/vampirism/recipes/alchemical_cauldron/pure_salt.json"))) {
            pureSalt = JsonParser.parseReader(reader).getAsJsonObject();
        }
        JsonObject fluid = pureSalt.getAsJsonObject("fluid");
        assertEquals("minecraft:water", fluid.get("fluid").getAsString());
        assertFalse(fluid.has("amount"));
        assertEquals(1, AlchemicalCauldronFluidAmountPolicy.parseMillibuckets(fluid));

        String recipeSource = Files.readString(Path.of(
                "src/main/java/de/teamlapen/vampirism/recipes/AlchemicalCauldronRecipe.java"));
        assertTrue(recipeSource.contains("buffer.writeResourceLocation(BuiltInRegistries.FLUID.getKey(recipe.genericFluid))"));
        assertTrue(recipeSource.contains("buffer.writeVarInt(recipe.genericFluidAmountMillibuckets)"));
        assertTrue(recipeSource.contains("buffer.readResourceLocation()"));
        assertTrue(recipeSource.contains("buffer.readVarInt()"));
        assertTrue(recipeSource.contains("if (fluid.has(\"data\"))"));
        assertTrue(recipeSource.contains("AlchemicalCauldronFluidStorage.canConsume"));

        String storageSource = Files.readString(Path.of(
                "src/main/java/de/teamlapen/vampirism/recipes/AlchemicalCauldronFluidStorage.java"));
        assertTrue(storageSource.contains("if (!hasEnough(storage, fluid, requiredDroplets))"));
        assertTrue(storageSource.contains("!hasEnough(storage, fluid, requiredDroplets)"));
        assertTrue(storageSource.contains("fluid.equals(view.getResource())"));
    }

    @Test
    void rejectsNonPositiveAndNonIntegerAmounts() {
        assertThrows(JsonParseException.class, () -> AlchemicalCauldronFluidAmountPolicy.parseMillibuckets(
                JsonParser.parseString("{\"amount\":0}").getAsJsonObject()));
        assertThrows(JsonParseException.class, () -> AlchemicalCauldronFluidAmountPolicy.parseMillibuckets(
                JsonParser.parseString("{\"amount\":-1}").getAsJsonObject()));
        assertThrows(JsonParseException.class, () -> AlchemicalCauldronFluidAmountPolicy.parseMillibuckets(
                JsonParser.parseString("{\"amount\":1.5}").getAsJsonObject()));
        assertThrows(JsonParseException.class, () -> AlchemicalCauldronFluidAmountPolicy.parseMillibuckets(
                JsonParser.parseString("{\"amount\":\"5\"}").getAsJsonObject()));
        assertThrows(JsonParseException.class, () -> AlchemicalCauldronFluidAmountPolicy.parseMillibuckets(
                JsonParser.parseString("{\"amount\":2147483648}").getAsJsonObject()));
    }

    @Test
    void amountMatchingAndForgeBucketFallbackAreBounded() {
        assertFalse(AlchemicalCauldronFluidAmountPolicy.hasEnough(80, 81));
        assertTrue(AlchemicalCauldronFluidAmountPolicy.hasEnough(81, 81));
        assertTrue(AlchemicalCauldronFluidAmountPolicy.hasEnough(8_100, 81));
        assertEquals(81, AlchemicalCauldronFluidAmountPolicy.acceptedDrain(81, 81, 0));
        assertEquals(27_000, AlchemicalCauldronFluidAmountPolicy.acceptedDrain(81, 0, 27_000));
        assertEquals(0, AlchemicalCauldronFluidAmountPolicy.acceptedDrain(81, 80, 0));
    }
}
