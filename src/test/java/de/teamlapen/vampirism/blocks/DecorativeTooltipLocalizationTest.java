package de.teamlapen.vampirism.blocks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DecorativeTooltipLocalizationTest {
    private static final String KEY = "text.vampirism.decorative_only";

    @Test
    void decorativeTooltipHasForgeEnglishAndRussianValues() throws IOException {
        JsonObject en = JsonParser.parseString(Files.readString(Path.of(
                "src/main/resources/assets/vampirism/lang/en_us.json"))).getAsJsonObject();
        JsonObject ru = JsonParser.parseString(Files.readString(Path.of(
                "src/main/resources/assets/vampirism/lang/ru_ru.json"))).getAsJsonObject();
        assertEquals("Decorative block", en.get(KEY).getAsString());
        assertEquals("Декоративный блок", ru.get(KEY).getAsString());
    }
}
