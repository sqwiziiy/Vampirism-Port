package de.teamlapen.vampirism.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfigEditorLocalizationTest {
    @Test
    void everyPersistedSettingAndCategoryHasEnglishAndRussianLabelsAndDescriptions() throws Exception {
        for (String locale : List.of("en_us", "ru_ru")) {
            Path path = Path.of("src/main/resources/assets/vampirism/lang", locale + ".json");
            JsonObject lang = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            for (var schema : List.of(ConfigEditorSchema.client(), ConfigEditorSchema.common(), ConfigEditorSchema.server())) {
                for (ConfigSetting<?> setting : schema) {
                    String base = "gui.vampirism.config.setting." + setting.key();
                    assertLocalized(lang, base + ".name", locale);
                    assertLocalized(lang, base + ".description", locale);
                    assertLocalized(lang, "gui.vampirism.config.category." + setting.group().replace(' ', '_'), locale);
                }
            }
        }
    }

    private static void assertLocalized(JsonObject lang, String key, String locale) {
        assertTrue(lang.has(key), () -> locale + " missing " + key);
        assertFalse(lang.get(key).getAsString().isBlank(), () -> locale + " blank " + key);
        assertNotEquals(key, lang.get(key).getAsString(), locale);
    }
}
