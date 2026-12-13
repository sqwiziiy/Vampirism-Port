package de.teamlapen.vampirism.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlindingBatSpawnContractTest {
    private static final Path VAMPIRE_FOREST = Path.of(
            "src/main/resources/data/vampirism/worldgen/biome/vampire_forest.json");

    @Test
    void vampireForestDeclaresForgeEquivalentAmbientBlindingBatSpawn() throws IOException {
        JsonObject biome;
        try (Reader reader = Files.newBufferedReader(VAMPIRE_FOREST)) {
            biome = JsonParser.parseReader(reader).getAsJsonObject();
        }

        JsonArray ambientSpawns = biome.getAsJsonObject("spawners").getAsJsonArray("ambient");
        assertEquals(1, ambientSpawns.asList().stream()
                .filter(element -> "vampirism:blinding_bat".equals(
                        element.getAsJsonObject().get("type").getAsString()))
                .count());
        JsonObject blindingBat = ambientSpawns.asList().stream()
                .map(element -> element.getAsJsonObject())
                .filter(spawn -> "vampirism:blinding_bat".equals(spawn.get("type").getAsString()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Vampire Forest has no blinding bat spawn entry"));

        assertEquals(60, blindingBat.get("weight").getAsInt());
        assertEquals(2, blindingBat.get("minCount").getAsInt());
        assertEquals(4, blindingBat.get("maxCount").getAsInt());
    }
}
