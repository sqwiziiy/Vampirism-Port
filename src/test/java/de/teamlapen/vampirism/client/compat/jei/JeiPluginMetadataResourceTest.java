package de.teamlapen.vampirism.client.compat.jei;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JeiPluginMetadataResourceTest {
    private static final Path RESOURCES = Path.of("src/main/resources");

    @Test
    void optionalPluginEntrypointAndTranslationsAreRegisteredWithoutMakingJeiRequired() throws IOException {
        JsonObject metadata = read(RESOURCES.resolve("fabric.mod.json"));
        List<String> jeiEntrypoints = metadata.getAsJsonObject("entrypoints").getAsJsonArray("jei_mod_plugin")
                .asList().stream().map(element -> element.getAsString()).toList();
        assertEquals(List.of("de.teamlapen.vampirism.client.compat.jei.VampirismJeiPlugin"), jeiEntrypoints);
        assertTrue(Files.isRegularFile(Path.of("src/client/java/de/teamlapen/vampirism/client/compat/jei/VampirismJeiPlugin.java")));
        assertTrue(metadata.getAsJsonObject("suggests").has("jei"));
        assertFalse(metadata.getAsJsonObject("depends").has("jei"), "JEI must remain optional");

        JsonObject en = read(RESOURCES.resolve("assets/vampirism/lang/en_us.json"));
        JsonObject ru = read(RESOURCES.resolve("assets/vampirism/lang/ru_ru.json"));
        for (String key : List.of("jei.vampirism.brew_time", "jei.vampirism.blaze_powder_fuel",
                "jei.vampirism.cook_time", "jei.vampirism.experience", "jei.vampirism.fluid_amount",
                "jei.vampirism.required_level", "jei.vampirism.required_skill", "jei.vampirism.lava_amount")) {
            assertTrue(en.has(key), "missing English translation: " + key);
            assertTrue(ru.has(key), "missing Russian translation: " + key);
        }
    }

    private static JsonObject read(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
