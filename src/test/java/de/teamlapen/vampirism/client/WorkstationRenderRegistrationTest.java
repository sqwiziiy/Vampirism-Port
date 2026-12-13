package de.teamlapen.vampirism.client;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkstationRenderRegistrationTest {
    private static final Path RESOURCES = Path.of("src/main/resources/assets");
    private static final Path CLIENT_SOURCE = Path.of("src/client/java/de/teamlapen/vampirism/VampirismModFabricClient.java");

    @Test
    void actualClientInitializerRegistersOnlyTheThreeTargetTablesForCutout() throws IOException {
        String source = Files.readString(CLIENT_SOURCE);
        assertSingle(source, "BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.HUNTER_TABLE, RenderType.cutout());");
        assertSingle(source, "BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ALCHEMY_TABLE, RenderType.cutout());");
        assertSingle(source, "BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.POTION_TABLE, RenderType.cutout());");
    }

    @Test
    void everyModelSelectedByWorkstationBlockstatesDeclaresCutout() throws IOException {
        for (String blockstate : new String[]{"hunter_table", "alchemy_table", "potion_table"}) {
            JsonObject state = read("vampirism/blockstates/" + blockstate + ".json");
            Set<String> models = new HashSet<>();
            collectModels(state, models);
            assertTrue(!models.isEmpty(), blockstate + " must select at least one model");
            for (String modelId : models) {
                JsonObject model = readModel(modelId);
                assertEquals("minecraft:cutout", model.get("render_type").getAsString(), modelId);
            }
        }
    }

    @Test
    void alchemicalLiquidTintRegistrationUsesTheRealBlockAndOnlyTintIndex255() throws IOException {
        String source = Files.readString(CLIENT_SOURCE);
        assertTrue(source.contains("ColorProviderRegistry.BLOCK.register(VampirismModFabricClient::getAlchemicalCauldronTint"));
        assertTrue(source.contains("ModBlocks.ALCHEMICAL_CAULDRON);"));
        assertTrue(source.contains("if (tintIndex != 255 || world == null || pos == null)"));
        assertTrue(source.contains("FluidVariantRendering.getColor(view.getResource(), world, pos)"));
        assertTrue(source.contains("return ModRecipes.getLiquidColor(liquid);"));

        JsonObject liquidModel = read("vampirism/models/block/alchemy_cauldron_liquid.json");
        assertEquals(255, liquidModel.getAsJsonArray("elements").get(0).getAsJsonObject()
                .getAsJsonObject("faces").getAsJsonObject("up").get("tintindex").getAsInt());
    }

    private static void assertSingle(String source, String call) {
        assertEquals(1, occurrences(source, call), call);
    }

    private static int occurrences(String source, String value) {
        int count = 0;
        int from = 0;
        while ((from = source.indexOf(value, from)) >= 0) {
            count++;
            from += value.length();
        }
        return count;
    }

    private static void collectModels(JsonElement element, Set<String> models) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("model") && object.get("model").isJsonPrimitive()) {
                models.add(object.get("model").getAsString());
            }
            object.entrySet().forEach(entry -> collectModels(entry.getValue(), models));
        } else if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            array.forEach(child -> collectModels(child, models));
        }
    }

    private static JsonObject readModel(String modelId) throws IOException {
        String[] parts = modelId.split(":", 2);
        assertEquals(2, parts.length, modelId);
        return read(parts[0] + "/models/" + parts[1] + ".json");
    }

    private static JsonObject read(String relative) throws IOException {
        Path path = RESOURCES.resolve(relative);
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
