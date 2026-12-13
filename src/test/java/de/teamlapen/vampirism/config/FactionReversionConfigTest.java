package de.teamlapen.vampirism.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.teamlapen.vampirism.util.FactionReversionPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FactionReversionConfigTest {
    @TempDir Path tempDir;

    @Test
    void lethalPolicyUsesHardcoreAndServerOptOutTruthTable() {
        assertTrue(FactionReversionPolicy.shouldDie(false, false));
        assertFalse(FactionReversionPolicy.shouldDie(false, true));
        assertFalse(FactionReversionPolicy.shouldDie(true, false));
        assertFalse(FactionReversionPolicy.shouldDie(true, true));
    }

    @Test
    void fileBackedOptionDefaultsOverridesRejectsInvalidAndResetsBetweenWorlds() throws Exception {
        Path firstWorld = tempDir.resolve("first");
        VampirismConfig.loadServerSettings(firstWorld);
        assertFalse(VampirismConfig.SERVER.allowFactionResetWithoutDeath.get());

        Path firstConfig = firstWorld.resolve("serverconfig/vampirism-server.properties");
        Files.writeString(firstConfig, "allowFactionResetWithoutDeath=true\n");
        VampirismConfig.loadServerSettings(firstWorld);
        assertTrue(VampirismConfig.SERVER.allowFactionResetWithoutDeath.get());

        Files.writeString(firstConfig, "allowFactionResetWithoutDeath=false\n");
        VampirismConfig.loadServerSettings(firstWorld);
        assertFalse(VampirismConfig.SERVER.allowFactionResetWithoutDeath.get());

        Files.writeString(firstConfig, "allowFactionResetWithoutDeath=perhaps\n");
        VampirismConfig.loadServerSettings(firstWorld);
        assertFalse(VampirismConfig.SERVER.allowFactionResetWithoutDeath.get());

        Path secondWorld = tempDir.resolve("second");
        VampirismConfig.loadServerSettings(secondWorld);
        assertFalse(VampirismConfig.SERVER.allowFactionResetWithoutDeath.get());
    }

    @Test
    void missingKeyMigrationAppendsWithoutChangingExistingConfigBytes() throws Exception {
        Path world = tempDir.resolve("migration");
        Path config = world.resolve("serverconfig/vampirism-server.properties");
        Files.createDirectories(config.getParent());
        byte[] oldBytes = "# owner note\r\nunknownOption=keep\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(config, oldBytes);

        VampirismConfig.loadServerSettings(world);

        byte[] migrated = Files.readAllBytes(config);
        assertTrue(startsWith(migrated, oldBytes));
        Properties properties = ConfigPropertiesFile.parse(migrated);
        assertEquals("keep", properties.getProperty("unknownOption"));
        assertEquals("false", properties.getProperty("allowFactionResetWithoutDeath"));
        assertTrue(Files.readString(config).contains("port-specific"));
    }

    @Test
    void ritualDamageResourcesAndLocalizedMessagesArePresent() throws Exception {
        JsonObject vampire = readJson("src/main/resources/data/vampirism/damage_type/faction_reversion_vampire.json");
        JsonObject hunter = readJson("src/main/resources/data/vampirism/damage_type/faction_reversion_hunter.json");
        assertEquals("faction_reversion_vampire", vampire.get("message_id").getAsString());
        assertEquals("faction_reversion_hunter", hunter.get("message_id").getAsString());

        JsonObject tag = readJson("src/main/resources/data/minecraft/tags/damage_type/bypasses_invulnerability.json");
        assertFalse(tag.get("replace").getAsBoolean());
        assertEquals(2, tag.getAsJsonArray("values").size());

        JsonObject en = readJson("src/main/resources/assets/vampirism/lang/en_us.json");
        JsonObject ru = readJson("src/main/resources/assets/vampirism/lang/ru_ru.json");
        assertEquals("%1$s renounced vampirism.", en.get("death.attack.faction_reversion_vampire").getAsString());
        assertEquals("%1$s abandoned the hunter's path.", en.get("death.attack.faction_reversion_hunter").getAsString());
        assertEquals("%1$s отказался от вампиризма.", ru.get("death.attack.faction_reversion_vampire").getAsString());
        assertEquals("%1$s оставил путь охотника.", ru.get("death.attack.faction_reversion_hunter").getAsString());
    }

    private static JsonObject readJson(String path) throws Exception {
        try (var reader = Files.newBufferedReader(Path.of(path))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) if (bytes[i] != prefix[i]) return false;
        return true;
    }
}
