package de.teamlapen.vampirism.blocks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PotionTableSoundResourceTest {
    private static final Path RESOURCES = Path.of("src/main/resources");

    @Test
    void registeredSoundUsesTheForgeEventIdAndPinnedVanillaAlias() throws IOException {
        JsonObject sounds;
        try (Reader reader = Files.newBufferedReader(RESOURCES.resolve("assets/vampirism/sounds.json"))) {
            sounds = JsonParser.parseReader(reader).getAsJsonObject();
        }
        JsonObject event = sounds.getAsJsonObject("block.potion_table_crafting");
        assertTrue(event != null, "Potion Table sound event must be present");
        JsonObject sound = event.getAsJsonArray("sounds").get(0).getAsJsonObject();
        assertEquals("minecraft:block.brewing_stand.brew", sound.get("name").getAsString());
        assertEquals("event", sound.get("type").getAsString());
        assertTrue(!Files.exists(RESOURCES.resolve("assets/vampirism/sounds/reserved/block/potion_table_crafting.ogg")));

        String registration = Files.readString(Path.of("src/main/java/de/teamlapen/vampirism/core/ModSounds.java"));
        String blockEntity = Files.readString(Path.of("src/main/java/de/teamlapen/vampirism/blockentity/PotionTableBlockEntity.java"));
        assertEquals(1, occurrences(registration, "POTION_TABLE_CRAFTING = register(\"block.potion_table_crafting\")"));
        assertEquals(1, occurrences(blockEntity,
                "level.playSound(null, worldPosition, ModSounds.POTION_TABLE_CRAFTING, SoundSource.BLOCKS, 1.0F, 1.0F)"));
        assertTrue(!blockEntity.contains("BREWING_STAND_BREW"));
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
}
