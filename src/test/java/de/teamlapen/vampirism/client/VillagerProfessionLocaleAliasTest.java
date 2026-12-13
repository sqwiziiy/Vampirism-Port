package de.teamlapen.vampirism.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillagerProfessionLocaleAliasTest {
    private static final Map<String, String> RUSSIAN = Map.of(
            "entity.minecraft.villager.priest", "Священник",
            "entity.minecraft.villager.hunter_expert", "Эксперт по охотникам",
            "entity.minecraft.villager.vampire_expert", "Эксперт по вампирам",
            "entity.minecraft.villager.vampirism.priest", "Священник",
            "entity.minecraft.villager.vampirism.hunter_expert", "Эксперт по охотникам",
            "entity.minecraft.villager.vampirism.vampire_expert", "Эксперт по вампирам");
    private static final Map<String, String> ENGLISH = Map.of(
            "entity.minecraft.villager.priest", "Priest",
            "entity.minecraft.villager.hunter_expert", "Hunter Expert",
            "entity.minecraft.villager.vampire_expert", "Vampire Expert",
            "entity.minecraft.villager.vampirism.priest", "Priest",
            "entity.minecraft.villager.vampirism.hunter_expert", "Hunter Expert",
            "entity.minecraft.villager.vampirism.vampire_expert", "Vampire Expert");

    @Test
    void jadeObservedProfessionAliasesAndNamespacedKeysArePackagedOnceInBothLocales() throws IOException {
        assertLocale("ru_ru", RUSSIAN);
        assertLocale("en_us", ENGLISH);
    }

    private static void assertLocale(String locale, Map<String, String> expected) throws IOException {
        String path = "/assets/vampirism/lang/" + locale + ".json";
        try (InputStream stream = VillagerProfessionLocaleAliasTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "missing packaged locale " + path);
            String source = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            JsonObject entries = JsonParser.parseString(source).getAsJsonObject();
            for (Map.Entry<String, String> translation : expected.entrySet()) {
                assertTrue(entries.has(translation.getKey()), locale + " missing " + translation.getKey());
                assertEquals(translation.getValue(), entries.get(translation.getKey()).getAsString(), translation.getKey());
                assertEquals(1, occurrences(source, "\"" + translation.getKey() + "\""),
                        locale + " must define " + translation.getKey() + " exactly once");
            }
        }
    }

    private static int occurrences(String source, String needle) {
        int count = 0;
        int from = 0;
        while ((from = source.indexOf(needle, from)) >= 0) {
            count++;
            from += needle.length();
        }
        return count;
    }
}
