package de.teamlapen.vampirism.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ConfigEditSessionTest {
    @TempDir Path temp;

    @AfterEach
    void reset() {
        VampirismConfig.resetServerSettings();
        VampirismConfig.CLIENT.guiLevelOffsetY.reset();
        VampirismConfig.CLIENT.renderVampireEyes.reset();
        VampirismConfig.COMMON.umbrella.reset();
    }

    private Path config() throws IOException { return Files.createDirectories(temp.resolve("config")).toRealPath(); }
    private Path world(String name) throws IOException {
        return Files.createDirectories(temp.resolve(name)).toRealPath();
    }
    private ConfigEditSession open(ConfigEditSession.Scope scope) throws IOException {
        return ConfigEditSession.openGlobal(scope, config());
    }

    @Test
    void openingAndCancellingOrSavingUnchangedCreatesNoFile() throws Exception {
        Path path = config().resolve(VampirismConfig.CLIENT_CONFIG_FILE);
        var editor = open(ConfigEditSession.Scope.CLIENT);
        assertEquals(ConfigEditorSchema.client().size(), editor.values().size());
        assertTrue(editor.invalidValues().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> editor.values().put("guiLevelOffsetY", "1"));
        assertFalse(Files.exists(path));
        editor.save(editor.values());
        assertFalse(Files.exists(path));
        var discarded = open(ConfigEditSession.Scope.CLIENT);
        assertEquals(editor.values(), discarded.values());
        assertFalse(Files.exists(path));
    }

    @Test
    void explicitChangesAreValidatedAtomicallyAndNeverTouchRuntimeUntilRestart() throws Exception {
        Path client = config().resolve(VampirismConfig.CLIENT_CONFIG_FILE);
        String current = open(ConfigEditSession.Scope.CLIENT).values().get("guiLevelOffsetY");
        var editor = open(ConfigEditSession.Scope.CLIENT);
        int changed = current.equals("17") ? 18 : 17;
        assertThrows(IllegalArgumentException.class, () -> editor.save(Map.of(
                "guiLevelOffsetY", Integer.toString(changed), "renderVampireEyes", "maybe")));
        assertFalse(Files.exists(client));
        assertThrows(IllegalArgumentException.class, () -> editor.save(Map.of("dbnoDurationSeconds", "5")));
        assertFalse(Files.exists(client));
        editor.save(Map.of("guiLevelOffsetY", Integer.toString(changed)));
        assertEquals(Integer.toString(changed), editor.values().get("guiLevelOffsetY"));
        assertEquals(current, Integer.toString(VampirismConfig.CLIENT.guiLevelOffsetY.get()));
        VampirismConfig.loadClientSettings(config());
        assertEquals(changed, VampirismConfig.CLIENT.guiLevelOffsetY.get());
    }

    @Test
    void preservesUnknownBytesCommentsEscapesDuplicatesAndContinuations() throws Exception {
        Path path = config().resolve(VampirismConfig.CLIENT_CONFIG_FILE);
        String prefix = "# owner note \\ not a continuation\r\n"
                + "future\\ option: intact\\\r\n  string\r\n"
                + "renderVampireEyes: false\r\n"
                + "! keep this comment\\\r\n";
        String suffix = "# do not reformat\r\nother=Привет\\u0041";
        Files.writeString(path, prefix + "renderVampire\\u0045yes = tr\\\r\n ue\r\n" + suffix);
        var editor = open(ConfigEditSession.Scope.CLIENT);
        assertEquals("true", editor.values().get("renderVampireEyes"));
        editor.save(Map.of("renderVampireEyes", "false"));
        assertEquals(prefix + "renderVampireEyes=false\r\n" + suffix, Files.readString(path));
        assertEquals("false", ConfigPropertiesFile.parse(Files.readAllBytes(path)).getProperty("renderVampireEyes"));
        assertEquals("intactstring", ConfigPropertiesFile.parse(Files.readAllBytes(path)).getProperty("future option"));
    }

    @Test
    void malformedFilesNeverGetOverwrittenAndInvalidFieldsRequireExplicitEdit() throws Exception {
        Path path = config().resolve(VampirismConfig.CLIENT_CONFIG_FILE);
        String bad = "guiLevelOffsetY=9876543\n# owner\nrenderVampireEyes=true\n";
        Files.writeString(path, bad);
        var editor = open(ConfigEditSession.Scope.CLIENT);
        assertEquals("9876543", editor.invalidValues().get("guiLevelOffsetY"));
        editor.save(Map.of("renderVampireEyes", "false"));
        assertTrue(Files.readString(path).startsWith("guiLevelOffsetY=9876543\n# owner\n"));
        assertTrue(editor.invalidValues().containsKey("guiLevelOffsetY"));
        editor.save(Map.of("guiLevelOffsetY", editor.values().get("guiLevelOffsetY")));
        assertFalse(editor.invalidValues().containsKey("guiLevelOffsetY"));

        Files.writeString(path, "broken=\\uXYZQ\n");
        assertThrows(IOException.class, () -> open(ConfigEditSession.Scope.CLIENT));
        assertEquals("broken=\\uXYZQ\n", Files.readString(path));
        Files.write(path, new byte[] {(byte) 0xC0, 0x20});
        assertThrows(IOException.class, () -> open(ConfigEditSession.Scope.CLIENT));
        assertArrayEquals(new byte[] {(byte) 0xC0, 0x20}, Files.readAllBytes(path));
        Files.writeString(path, "unknown=value\\\n");
        var unfinished = open(ConfigEditSession.Scope.CLIENT);
        assertThrows(IOException.class, () -> unfinished.save(Map.of("renderVampireEyes", "false")));
        assertEquals("unknown=value\\\n", Files.readString(path));
    }

    @Test
    void staleAndConcurrentlyCreatedFilesAreNotReplaced() throws Exception {
        Path path = config().resolve(VampirismConfig.CLIENT_CONFIG_FILE);
        Files.writeString(path, "renderVampireEyes=true\n");
        var a = open(ConfigEditSession.Scope.CLIENT);
        var b = open(ConfigEditSession.Scope.CLIENT);
        a.save(Map.of("renderVampireEyes", "false"));
        assertThrows(IOException.class, () -> b.save(Map.of("guiLevelOffsetY", "100")));
        assertEquals("renderVampireEyes=false\n", Files.readString(path));
        var snapshot = ConfigPropertiesFile.snapshot(path);
        assertThrows(IOException.class, () -> ConfigPropertiesFile.replace(path, snapshot,
                Map.of("renderVampireEyes", "true"), () -> Files.writeString(path, "future=external\n")));
        assertEquals("future=external\n", Files.readString(path));

        Files.delete(path);
        var absent = ConfigPropertiesFile.snapshot(path);
        assertThrows(IOException.class, () -> ConfigPropertiesFile.replace(path, absent,
                Map.of("renderVampireEyes", "false"), () -> Files.writeString(path, "future=new\n")));
        assertEquals("future=new\n", Files.readString(path));
    }

    @Test
    void readOnlyPermissionsAndOwnershipBoundary() throws Exception {
        Path path = config().resolve(VampirismConfig.CLIENT_CONFIG_FILE);
        Files.writeString(path, "renderVampireEyes=true\n");
        if (Files.getFileStore(path).supportsFileAttributeView("posix")) {
            var protectedMode = PosixFilePermissions.fromString("r--------");
            Files.setPosixFilePermissions(path, protectedMode);
            var editor = open(ConfigEditSession.Scope.CLIENT);
            assertThrows(IOException.class, () -> editor.save(Map.of("renderVampireEyes", "false")));
            assertEquals("renderVampireEyes=true\n", Files.readString(path));
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"));
            var writable = open(ConfigEditSession.Scope.CLIENT);
            writable.save(Map.of("renderVampireEyes", "false"));
            assertEquals(PosixFilePermissions.fromString("rw-------"), Files.getPosixFilePermissions(path));
        }
    }

    @Test
    void refusesSymlinkToAlternateConfigFileOrWorldDirectory() throws Exception {
        Path outside = temp.resolve("private.properties");
        Files.writeString(outside, "renderVampireEyes=true\n");
        Path configFile = config().resolve(VampirismConfig.CLIENT_CONFIG_FILE);
        try { Files.createSymbolicLink(configFile, outside); }
        catch (UnsupportedOperationException | java.nio.file.FileSystemException unavailable) { return; }
        assertThrows(IOException.class, () -> open(ConfigEditSession.Scope.CLIENT));
        assertEquals("renderVampireEyes=true\n", Files.readString(outside));
        Path world = world("world");
        Files.createSymbolicLink(world.resolve("serverconfig"), config());
        assertThrows(IOException.class, () -> ConfigEditSession.worldConfigPath(world));
    }

    @Test
    void commonIsGlobalAndTemplateAppliesOnlyToPositiveNewWorldCreation() throws Exception {
        var common = open(ConfigEditSession.Scope.COMMON);
        common.save(Map.of("umbrella", "true"));
        assertFalse(VampirismConfig.COMMON.umbrella.get());
        VampirismConfig.loadCommonSettings(config());
        assertTrue(VampirismConfig.COMMON.umbrella.get());

        var template = open(ConfigEditSession.Scope.TEMPLATE);
        template.save(Map.of("dbnoDurationSeconds", "123"));
        assertEquals(60, VampirismConfig.SERVER.vpDbnoDurationSeconds.get());

        Path old = world("old");
        Files.writeString(old.resolve("level.dat"), "existing save");
        assertFalse(WorldConfigTemplate.initialize(old, config(), false));
        assertThrows(IOException.class, () -> WorldConfigTemplate.initialize(old, config(), true)); // even an erroneous new flag is insufficient
        assertFalse(Files.exists(old.resolve("serverconfig")));
        VampirismConfig.loadServerSettings(old);
        assertEquals(60, VampirismConfig.SERVER.vpDbnoDurationSeconds.get());

        Path fresh = world("fresh");
        Files.createDirectories(fresh.resolve("datapacks"));
        Files.writeString(fresh.resolve("session.lock"), "claimed new folder");
        assertTrue(WorldConfigTemplate.initialize(fresh, config(), true));
        assertEquals(60, VampirismConfig.SERVER.vpDbnoDurationSeconds.get()); // not a live change
        VampirismConfig.loadServerSettings(fresh);
        assertEquals(123, VampirismConfig.SERVER.vpDbnoDurationSeconds.get());
        String current = Files.readString(ConfigEditSession.worldConfigPath(fresh));
        template.save(Map.of("dbnoDurationSeconds", "321"));
        assertThrows(IOException.class, () -> WorldConfigTemplate.initialize(fresh, config(), true));
        assertEquals(current, Files.readString(ConfigEditSession.worldConfigPath(fresh)));
        Path other = world("other");
        assertTrue(WorldConfigTemplate.initialize(other, config(), true));
        VampirismConfig.loadServerSettings(other);
        assertEquals(321, VampirismConfig.SERVER.vpDbnoDurationSeconds.get());
        VampirismConfig.loadServerSettings(old);
        assertEquals(60, VampirismConfig.SERVER.vpDbnoDurationSeconds.get());
        assertTrue(VampirismConfig.COMMON.umbrella.get()); // global across all worlds
    }

    @Test
    void missingOrInvalidTemplateNeverCopiesUnknownValuesNorOverwritesWorld() throws Exception {
        Path root = world("unused");
        Path template = config().resolve(ConfigEditSession.TEMPLATE_CONFIG_FILE);
        assertFalse(WorldConfigTemplate.initialize(root, config(), true));
        assertFalse(Files.exists(root.resolve("serverconfig")));
        Files.writeString(template, "dbnoDurationSeconds=999999\nfutureSetting=private\n");
        assertThrows(IOException.class, () -> WorldConfigTemplate.initialize(root, config(), true));
        assertFalse(Files.exists(root.resolve("serverconfig")));
        Files.writeString(template, "dbnoDurationSeconds=99\nfutureSetting=private\n");
        assertTrue(WorldConfigTemplate.initialize(root, config(), true));
        assertEquals("dbnoDurationSeconds=99\n", Files.readString(ConfigEditSession.worldConfigPath(root)));
        assertTrue(Files.readString(template).contains("futureSetting=private"));
        Path corrupted = world("old-missing-level-dat");
        Files.createDirectories(corrupted.resolve("region"));
        assertThrows(IOException.class, () -> WorldConfigTemplate.initialize(corrupted, config(), true));
        assertFalse(Files.exists(corrupted.resolve("serverconfig")));
    }

    @Test
    void newWorldWithOtherModsServerConfigCanSeedOnlyOurAbsentTarget() throws Exception {
        Path fresh = world("new-with-other-mod");
        Path directory = Files.createDirectories(fresh.resolve("serverconfig"));
        Path unrelated = directory.resolve("other-mod.toml");
        byte[] otherConfig = "# other mod\r\nvalue=6\r\n".getBytes(StandardCharsets.UTF_8);
        Files.write(unrelated, otherConfig);
        open(ConfigEditSession.Scope.TEMPLATE).save(Map.of("dbnoDurationSeconds", "102"));
        assertTrue(WorldConfigTemplate.initialize(fresh, config(), true));
        Path ours = ConfigEditSession.worldConfigPath(fresh);
        assertEquals("dbnoDurationSeconds=102\n", Files.readString(ours));
        assertArrayEquals(otherConfig, Files.readAllBytes(unrelated));
        assertThrows(IOException.class, () -> WorldConfigTemplate.initialize(fresh, config(), true));
        assertEquals("dbnoDurationSeconds=102\n", Files.readString(ours));
        assertArrayEquals(otherConfig, Files.readAllBytes(unrelated));

        Path existing = world("existing-with-other-mod");
        Path existingOther = Files.createDirectories(existing.resolve("serverconfig")).resolve("other-mod.toml");
        Files.write(existingOther, otherConfig);
        Files.writeString(existing.resolve("level.dat"), "existing world");
        assertThrows(IOException.class, () -> WorldConfigTemplate.initialize(existing, config(), true));
        assertFalse(Files.exists(ConfigEditSession.worldConfigPath(existing)));
        assertArrayEquals(otherConfig, Files.readAllBytes(existingOther));
    }

    @Test
    void noWorldContextNoWorldOperations() throws Exception {
        assertFalse(ConfigEditSession.canEditWorld(null));
        assertThrows(IOException.class, () -> ConfigEditSession.open(ConfigEditSession.Scope.WORLD, null));
        assertThrows(IllegalArgumentException.class, () -> ConfigEditSession.openGlobal(ConfigEditSession.Scope.WORLD, config()));
        assertFalse(Files.exists(config().resolve(VampirismConfig.SERVER_CONFIG_FILE)));
    }
}
