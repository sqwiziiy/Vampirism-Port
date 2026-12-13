package de.teamlapen.vampirism.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinionCommandLocaleTest {
    private static final String COMMAND_PREFIX = "text.vampirism.minion.command.";
    private static final String TASK_PREFIX = "minion_task.vampirism.";

    @Test
    void russianCoversEveryEnglishMinionCommandAndTaskWithMatchingPlaceholders() throws IOException {
        JsonObject english = readLocale("en_us");
        JsonObject russian = readLocale("ru_ru");

        for (String key : english.keySet()) {
            if (key.startsWith(COMMAND_PREFIX) || key.startsWith(TASK_PREFIX)) {
                assertTrue(russian.has(key), "Missing Russian minion command/task translation: " + key);
                assertEquals(placeholders(english.get(key).getAsString()), placeholders(russian.get(key).getAsString()),
                        "Placeholder count differs for " + key);
            }
        }

        assertEquals("Охранять территорию", russian.get("minion_task.vampirism.defend_area").getAsString());
        assertEquals("Оставайся здесь", russian.get("minion_task.vampirism.stay").getAsString());
        assertEquals("Следуй за мной", russian.get("minion_task.vampirism.follow_lord").getAsString());
        assertEquals("Защищать лорда", russian.get("minion_task.vampirism.protect_lord").getAsString());
        assertEquals("Собирать ресурсы", russian.get("minion_task.vampirism.collect_hunter_items").getAsString());
        assertEquals("Собирать кровь", russian.get("minion_task.vampirism.collect_blood").getAsString());
        assertEquals("Ничего не делать", russian.get("minion_task.vampirism.nothing").getAsString());
        assertEquals("Миньон игнорирует глобальные команды", russian.get(COMMAND_PREFIX + "task_locked").getAsString());
        assertEquals("All eligible minions are ignoring global commands",
                english.get(COMMAND_PREFIX + "all_task_locked").getAsString());
        assertEquals("Все подходящие миньоны игнорируют глобальные команды",
                russian.get(COMMAND_PREFIX + "all_task_locked").getAsString());
        assertEquals("Reset key bindings", english.get("gui.vampirism.reset_key_bindings").getAsString());
        assertEquals("Сбросить привязки клавиш", russian.get("gui.vampirism.reset_key_bindings").getAsString());
        assertNotNull(english.get("text.vampirism.open_settings"));
        assertNotNull(russian.get("text.vampirism.open_settings"));
    }

    private static JsonObject readLocale(String locale) throws IOException {
        String path = "/assets/vampirism/lang/" + locale + ".json";
        String source;
        try (InputStream stream = MinionCommandLocaleTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing language resource " + path);
            source = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        JsonObject parsed = JsonParser.parseString(source).getAsJsonObject();
        try (JsonReader reader = new JsonReader(new StringReader(source))) {
            reader.setLenient(false);
            reader.beginObject();
            Set<String> seen = new HashSet<>();
            while (reader.hasNext()) {
                String key = reader.nextName();
                boolean relevant = key.startsWith(COMMAND_PREFIX) || key.startsWith(TASK_PREFIX);
                if (relevant) {
                    assertTrue(seen.add(key), "Duplicate minion command/task translation key: " + key + " in " + locale);
                }
                JsonElement ignoredValue = JsonParser.parseReader(reader);
                assertNotNull(ignoredValue, "Invalid value for " + key + " in " + locale);
            }
            reader.endObject();
            assertEquals(JsonToken.END_DOCUMENT, reader.peek(), "Unexpected trailing JSON in " + locale);
        }
        return parsed;
    }

    private static long placeholders(String value) {
        Matcher matcher = Pattern.compile("%s").matcher(value);
        long count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
