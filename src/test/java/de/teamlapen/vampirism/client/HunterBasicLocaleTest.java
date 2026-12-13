package de.teamlapen.vampirism.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HunterBasicLocaleTest {

    @Test
    void basicTrainingTitleHasShortRussianAndEnglishTranslations() throws IOException {
        String russian = readLocale("ru_ru");
        String english = readLocale("en_us");

        assertTrue(russian.contains("\"container.hunterbasic\": \"Основы\""));
        assertTrue(english.contains("\"container.hunterbasic\": \"Basics\""));
    }

    private static String readLocale(String locale) throws IOException {
        String path = "/assets/vampirism/lang/" + locale + ".json";
        try (InputStream stream = HunterBasicLocaleTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing language resource " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
