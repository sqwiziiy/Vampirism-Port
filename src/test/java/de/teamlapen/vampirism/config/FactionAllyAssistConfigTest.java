package de.teamlapen.vampirism.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FactionAllyAssistConfigTest {
    @TempDir Path tempDir;

    @AfterEach
    void reset() {
        VampirismConfig.resetServerSettings();
    }

    @Test
    void defaultEnabledAndExplicitFalseRestoresForgeBehavior() throws Exception {
        Path world = tempDir.resolve("one");
        Path config = world.resolve("serverconfig/vampirism-server.properties");
        VampirismConfig.loadServerSettings(world);
        assertTrue(VampirismConfig.SERVER.factionAllyAssist.get());
        assertEquals("true", ConfigPropertiesFile.parse(Files.readAllBytes(config)).getProperty("factionAllyAssist"));

        Files.writeString(config, "factionAllyAssist=false\n");
        VampirismConfig.loadServerSettings(world);
        assertFalse(VampirismConfig.SERVER.factionAllyAssist.get());

        Files.writeString(config, "factionAllyAssist=invalid\n");
        VampirismConfig.loadServerSettings(world);
        assertTrue(VampirismConfig.SERVER.factionAllyAssist.get());

        VampirismConfig.loadServerSettings(tempDir.resolve("two"));
        assertTrue(VampirismConfig.SERVER.factionAllyAssist.get());
    }

    @Test
    void existingConfigMigratesAppendOnlyAndKeepsExplicitOptOut() throws Exception {
        Path world = tempDir.resolve("migration");
        Path config = world.resolve("serverconfig/vampirism-server.properties");
        Files.createDirectories(config.getParent());
        byte[] old = "# owner note\r\nunknownOption=keep\r\n".getBytes(StandardCharsets.UTF_8);
        Files.write(config, old);
        VampirismConfig.loadServerSettings(world);

        byte[] migrated = Files.readAllBytes(config);
        assertArrayEquals(old, java.util.Arrays.copyOf(migrated, old.length));
        var parsed = ConfigPropertiesFile.parse(migrated);
        assertEquals("keep", parsed.getProperty("unknownOption"));
        assertEquals("true", parsed.getProperty("factionAllyAssist"));
        assertTrue(VampirismConfig.SERVER.factionAllyAssist.get());

        Files.writeString(config, "# owner note\nfactionAllyAssist=false\n");
        VampirismConfig.loadServerSettings(world);
        assertFalse(VampirismConfig.SERVER.factionAllyAssist.get());
        assertEquals("false", ConfigPropertiesFile.parse(Files.readAllBytes(config)).getProperty("factionAllyAssist"));
    }
}
