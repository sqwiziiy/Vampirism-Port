package de.teamlapen.vampirism.blocks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlchemicalCauldronRenderLayerTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/vampirism");
    private static final Path CLIENT_INITIALIZER = Path.of(
            "src/client/java/de/teamlapen/vampirism/VampirismModFabricClient.java");

    @Test
    void multipartModelsKeepForgeCutoutAndLitFireSelection() throws IOException {
        JsonObject blockstate = read(ASSETS.resolve("blockstates/alchemical_cauldron.json"));
        assertEquals("vampirism:block/alchemy_cauldron", blockstate.getAsJsonArray("multipart")
                .get(0).getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());

        JsonObject litFire = blockstate.getAsJsonArray("multipart").get(1).getAsJsonObject();
        assertEquals("true", litFire.getAsJsonObject("when").get("lit").getAsString());
        assertEquals("vampirism:block/alchemy_cauldron_fire",
                litFire.getAsJsonObject("apply").get("model").getAsString());

        for (String model : List.of("alchemy_cauldron.json", "alchemy_cauldron_fire.json",
                "alchemy_cauldron_liquid.json")) {
            assertEquals("minecraft:cutout", read(ASSETS.resolve("models/block/" + model))
                    .get("render_type").getAsString(), model);
        }
    }

    @Test
    void fabricMapsTheCompositeCauldronOwnerToCutout() throws IOException {
        String initializer = Files.readString(CLIENT_INITIALIZER);
        assertTrue(initializer.contains(
                "BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ALCHEMICAL_CAULDRON, RenderType.cutout());"));
        assertTrue(initializer.contains(
                "BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ALCHEMICAL_FIRE, RenderType.cutout());"));
    }

    private static JsonObject read(Path path) throws IOException {
        try (var reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
