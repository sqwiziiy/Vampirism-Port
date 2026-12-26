package de.teamlapen.vampirism.config;

import de.teamlapen.vampirism.world.loot.conditions.WeakHumanHeartLootCondition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class WeakHeartLootConfigTest {
    private static final String KEY = "experimentalWeakHumanHeartLoot";
    @TempDir Path temp;

    @AfterEach
    void reset() {
        VampirismConfig.resetServerSettings();
    }

    @Test
    void defaultOnAndExistingConfigMigratesWithoutDiscardingUnrelatedValues() throws Exception {
        Path file = temp.resolve("serverconfig/vampirism-server.properties");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "# owner existing file\nusePermissions=true\nunknownModValue=keep\n");
        VampirismConfig.loadServerSettings(temp);
        assertTrue(VampirismConfig.SERVER.experimentalWeakHumanHeartLoot.get());
        assertTrue(VampirismConfig.SERVER.usePermissions.get());
        String migrated = Files.readString(file);
        assertTrue(migrated.startsWith("# owner existing file\nusePermissions=true\nunknownModValue=keep\n"));
        assertTrue(migrated.contains(KEY + "=true"));
        assertEquals(1L, migrated.lines().filter(line -> line.startsWith(KEY + "=")).count());

        ConfigSetting<?> setting = ConfigEditorSchema.server().stream().filter(s -> s.key().equals(KEY)).findFirst().orElseThrow();
        assertEquals(ConfigSetting.Kind.BOOLEAN, setting.kind());
        assertEquals("true", setting.formatDefault());
        assertEquals("false", setting.normalize("false"));
        assertEquals(ConfigEditorUnits.Unit.NONE, ConfigEditorUnits.forSetting(setting));
        assertTrue(ConfigEditorSchema.client().stream().noneMatch(s -> s.key().equals(KEY)));
        assertTrue(ConfigEditorSchema.common().stream().noneMatch(s -> s.key().equals(KEY)));
    }

    @Test
    void existingLootConditionReadsCurrentWorldConfigNotTheValueAtConstruction() throws Exception {
        // The condition deliberately ignores context and consumes no random numbers. A single
        // pre-created instance must follow world switches without a loot resource reload.
        var condition = WeakHumanHeartLootCondition.builder().build();
        Path first = temp.resolve("first");
        Path second = temp.resolve("second");
        Path firstConfig = first.resolve("serverconfig/vampirism-server.properties");
        Files.createDirectories(firstConfig.getParent());
        Files.writeString(firstConfig, KEY + "=false\n");
        VampirismConfig.loadServerSettings(first);
        assertFalse(condition.test(null));
        VampirismConfig.resetServerSettings();
        VampirismConfig.loadServerSettings(second);
        assertTrue(condition.test(null));
        VampirismConfig.loadServerSettings(first);
        assertFalse(condition.test(null));
        Files.writeString(firstConfig, KEY + "=unknown\n");
        VampirismConfig.loadServerSettings(first);
        assertTrue(condition.test(null), "invalid toggle falls back to default-on");
    }

    @Test
    void editorTemplateStoresExplicitOptOutAndSeedsOnlyNewWorld() throws Exception {
        Path configDir = temp.resolve("global");
        Files.createDirectories(configDir);
        var editor = ConfigEditSession.openGlobal(ConfigEditSession.Scope.TEMPLATE, configDir);
        assertEquals("true", editor.values().get(KEY));
        editor.save(Map.of(KEY, "false"));

        Path newWorld = Files.createDirectory(temp.resolve("newWorld"));
        assertTrue(WorldConfigTemplate.initialize(newWorld, configDir, true));
        Properties stored = ConfigPropertiesFile.parse(Files.readAllBytes(
                newWorld.resolve("serverconfig/vampirism-server.properties")));
        assertEquals("false", stored.getProperty(KEY));
        VampirismConfig.loadServerSettings(newWorld);
        assertFalse(VampirismConfig.SERVER.experimentalWeakHumanHeartLoot.get());

        Path unrelated = Files.createDirectory(temp.resolve("unrelated"));
        assertFalse(WorldConfigTemplate.initialize(unrelated, configDir, false));
        assertFalse(Files.exists(unrelated.resolve("serverconfig/vampirism-server.properties")));
    }
}
