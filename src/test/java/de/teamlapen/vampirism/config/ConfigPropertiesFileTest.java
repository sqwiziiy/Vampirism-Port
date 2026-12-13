package de.teamlapen.vampirism.config;

import org.apache.logging.log4j.LogManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Set;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigPropertiesFileTest {
    @TempDir
    Path tempDir;

    @Test
    void appendMigrationIsIdempotentAndPreservesExistingCrLfBytesAndLastDuplicate() throws Exception {
        Path file = tempDir.resolve("settings.properties");
        byte[] original = ("# owner comment\r\n" + "escaped\\ key=old\r\n" + "winner=first\r\n" + "winner=last\r\n")
                .getBytes(StandardCharsets.UTF_8);
        Files.write(file, original);
        List<ConfigSetting<?>> settings = new java.util.ArrayList<>();
        settings.add(bool("escaped key", false));
        settings.add(integer("newValue", 7));

        assertTrue(ConfigPropertiesFile.appendMissing(file, settings, LogManager.getLogger()));
        byte[] migrated = Files.readAllBytes(file);
        assertTrue(startsWith(migrated, original));
        Properties parsed = ConfigPropertiesFile.parse(migrated);
        assertEquals("old", parsed.getProperty("escaped key"));
        assertEquals("last", parsed.getProperty("winner"));
        assertEquals("7", parsed.getProperty("newValue"));
        assertTrue(ConfigPropertiesFile.appendMissing(file, settings, LogManager.getLogger()));
        assertEquals(java.util.Arrays.toString(migrated), java.util.Arrays.toString(Files.readAllBytes(file)));
    }

    @Test
    void malformedOrContinuedFilesRemainUntouched() throws Exception {
        Path continued = tempDir.resolve("continued.properties");
        byte[] continuedBytes = "existing=value\\\n".getBytes(StandardCharsets.UTF_8);
        Files.write(continued, continuedBytes);
        assertFalse(ConfigPropertiesFile.appendMissing(continued, List.of(bool("newOption", true)), LogManager.getLogger()));
        assertTrue(java.util.Arrays.equals(continuedBytes, Files.readAllBytes(continued)));

        Path malformed = tempDir.resolve("malformed.properties");
        byte[] malformedBytes = "bad=\\u12Q4\n".getBytes(StandardCharsets.UTF_8);
        Files.write(malformed, malformedBytes);
        assertFalse(ConfigPropertiesFile.appendMissing(malformed, List.of(bool("newOption", true)), LogManager.getLogger()));
        assertTrue(java.util.Arrays.equals(malformedBytes, Files.readAllBytes(malformed)));
    }

    @Test
    void concurrentEditBeforeAtomicReplaceIsNotLost() throws Exception {
        Path file = tempDir.resolve("concurrent.properties");
        Files.writeString(file, "kept=before\n");
        assertFalse(ConfigPropertiesFile.appendMissing(file, List.of(bool("newOption", true)), () -> {
            try {
                Files.writeString(file, "kept=concurrent\n");
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            }
        }, LogManager.getLogger()));
        assertEquals("kept=concurrent\n", Files.readString(file));
    }

    @Test
    void injectedWriteFailureAndReadOnlyFileLeaveOriginalBytesIntact() throws Exception {
        Path file = tempDir.resolve("unwritable.properties");
        byte[] original = "kept=before\n".getBytes(StandardCharsets.UTF_8);
        Files.write(file, original);
        var view = Files.getFileAttributeView(file, java.nio.file.attribute.PosixFileAttributeView.class);
        if (view != null) {
            Set<PosixFilePermission> readOnly = PosixFilePermissions.fromString("r--------");
            Files.setPosixFilePermissions(file, readOnly);
            assertFalse(ConfigPropertiesFile.appendMissing(file, List.of(bool("newOption", true)), LogManager.getLogger()));
            assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(file)));
        }

        Path failing = tempDir.resolve("injected-failure.properties");
        Files.write(failing, original);
        assertFalse(ConfigPropertiesFile.appendMissing(failing, List.of(bool("newOption", true)), () -> {
            throw new IllegalStateException("injected replace failure");
        }, LogManager.getLogger()));
        assertTrue(java.util.Arrays.equals(original, Files.readAllBytes(failing)));
    }

    @Test
    void migrationPreservesPosixPermissionsWhenSupported() throws Exception {
        Path file = tempDir.resolve("permissions.properties");
        Files.writeString(file, "kept=before\n");
        var view = Files.getFileAttributeView(file, java.nio.file.attribute.PosixFileAttributeView.class);
        if (view == null) return;
        Set<PosixFilePermission> expected = PosixFilePermissions.fromString("rw-------");
        Files.setPosixFilePermissions(file, expected);

        assertTrue(ConfigPropertiesFile.appendMissing(file, List.of(bool("newOption", true)), LogManager.getLogger()));
        assertEquals(expected, Files.getPosixFilePermissions(file));
    }

    @Test
    void everyTypedSchemaSettingIsGeneratedOnceWithItsDeclaredDefault() throws Exception {
        VampirismConfig.loadServerSettings(tempDir);
        List<ConfigSetting<?>> serverSettings = new java.util.ArrayList<>(VampirismConfigSettings.serverBalanceFileBacked());
        serverSettings.addAll(VampirismConfigSettings.server());
        assertGeneratedSettings(tempDir.resolve("serverconfig/vampirism-server.properties"), serverSettings);

        VampirismConfig.loadCommonSettings(tempDir);
        assertGeneratedSettings(tempDir.resolve("vampirism-common.properties"), VampirismConfigSettings.common());

        VampirismConfig.loadClientSettings(tempDir);
        assertGeneratedSettings(tempDir.resolve("vampirism-client.properties"), VampirismConfigSettings.client());
    }

    @Test
    void serverSettingsLoadIndependentOverridesAndRestoreDefaults() throws Exception {
        VampirismConfig.loadServerSettings(tempDir);
        assertEquals(50.0, VampirismConfig.BALANCE.vaTeleportMaxDistance.get());
        assertEquals(0.025f, VampirismConfig.BALANCE.vaBatFlightSpeed.get());
        Path serverFile = tempDir.resolve("serverconfig/vampirism-server.properties");
        String current = Files.readString(serverFile);
        assertTrue(current.contains("balance.vaTeleportMaxDistance=50"));
        assertTrue(current.contains("sunscreenBeaconDistance=32"));
        assertTrue(current.contains("autoCalculateEntityBlood=true"));
        assertTrue(current.contains("balance.vaSummonBatsAmount=16"));
        assertTrue(current.contains("Forge key: balance.village.phase1Duration"));
        assertTrue(current.contains("Forge key: balance.vampirePlayer.playerBloodSaturation"));
        assertEquals(80, VampirismConfig.BALANCE.viPhase1Duration.get());
        assertEquals(40000, VampirismConfig.BALANCE.viNotifyDistanceSQ.get());
        assertEquals(80, VampirismConfig.BALANCE.viForceTargetTime.get());
        assertEquals(100, VampirismConfig.BALANCE.viMaxTotemRadius.get());
        assertEquals(60, VampirismConfig.BALANCE.vaRegenCooldown.get());
        assertEquals(20, VampirismConfig.BALANCE.vaRegenDuration.get());
        assertEquals(1.5, VampirismConfig.BALANCE.vpPlayerBloodSaturation.get());

        Files.writeString(serverFile, "balance.vaTeleportMaxDistance=75\n"
                + "balance.vaBatFlightSpeed=0.1\n"
                + "sunscreenBeaconDistance=80\n"
                + "balance.vaSummonBatsAmount=40\n"
                + "balance.vaRegenCooldown=12\n"
                + "balance.vaRegenDuration=6\n"
                + "balance.vaRegenEnabled=false\n"
                + "balance.viPhase1Duration=100\n"
                + "balance.viNotifyDistanceSQ=1234\n"
                + "balance.viForceTargetTime=90\n"
                + "balance.viMaxTotemRadius=200\n"
                + "balance.vpBloodExhaustionFactor=1.25\n"
                + "balance.vpPlayerBloodSaturation=2.5\n"
                + "balance.vpNeonatalDuration=90\n"
                + "balance.itApplicableOilArmorReverse=true\n"
                + "balance.itApplicableOilPickaxeReverse=true\n"
                + "balance.itApplicableOilSwordReverse=true\n"
                + "disableFangInfection=true\n"
                + "batDimensionBlacklist=minecraft:the_end,minecraft:the_nether\n");
        VampirismConfig.loadServerSettings(tempDir);
        assertEquals(75.0, VampirismConfig.BALANCE.vaTeleportMaxDistance.get());
        assertEquals(0.1f, VampirismConfig.BALANCE.vaBatFlightSpeed.get());
        assertEquals(80, VampirismConfig.SERVER.sunscreenBeaconDistance.get());
        assertEquals(40, VampirismConfig.BALANCE.vaSummonBatsAmount.get());
        assertEquals(12, VampirismConfig.BALANCE.vaRegenCooldown.get());
        assertEquals(6, VampirismConfig.BALANCE.vaRegenDuration.get());
        assertFalse(VampirismConfig.BALANCE.vaRegenEnabled.get());
        assertEquals(100, VampirismConfig.BALANCE.viPhase1Duration.get());
        assertEquals(1234, VampirismConfig.BALANCE.viNotifyDistanceSQ.get());
        assertEquals(90, VampirismConfig.BALANCE.viForceTargetTime.get());
        assertEquals(200, VampirismConfig.BALANCE.viMaxTotemRadius.get());
        assertEquals(1.25, VampirismConfig.BALANCE.vpBloodExhaustionFactor.get());
        assertEquals(2.5, VampirismConfig.BALANCE.vpPlayerBloodSaturation.get());
        assertEquals(90, VampirismConfig.BALANCE.vpNeonatalDuration.get());
        assertTrue(VampirismConfig.BALANCE.itApplicableOilArmorReverse.get());
        assertTrue(VampirismConfig.BALANCE.itApplicableOilPickaxeReverse.get());
        assertTrue(VampirismConfig.BALANCE.itApplicableOilSwordReverse.get());
        assertTrue(VampirismConfig.SERVER.disableFangInfection.get());
        assertEquals(List.of("minecraft:the_end", "minecraft:the_nether"),
                VampirismConfig.SERVER.batDimensionBlacklist.get());

        Files.writeString(serverFile, "balance.vaTeleportMaxDistance=0\n"
                + "balance.vaBatFlightSpeed=NaN\n"
                + "sunscreenBeaconDistance=40001\n"
                + "balance.vaSummonBatsAmount=101\n"
                + "balance.vaRegenCooldown=-1\n"
                + "balance.viPhase1Duration=0\n"
                + "balance.viMaxTotemRadius=-1\n"
                + "balance.vpBloodExhaustionFactor=NaN\n"
                + "balance.vpPlayerBloodSaturation=0.2\n"
                + "balance.vpNeonatalDuration=0\n"
                + "balance.itApplicableOilArmorReverse=perhaps\n"
                + "balance.itApplicableOilPickaxeReverse=1\n"
                + "balance.itApplicableOilSwordReverse=\n"
                + "disableFangInfection=true\n");
        VampirismConfig.loadServerSettings(tempDir);
        assertEquals(50.0, VampirismConfig.BALANCE.vaTeleportMaxDistance.get());
        assertEquals(0.025f, VampirismConfig.BALANCE.vaBatFlightSpeed.get());
        assertEquals(32, VampirismConfig.SERVER.sunscreenBeaconDistance.get());
        assertEquals(16, VampirismConfig.BALANCE.vaSummonBatsAmount.get());
        assertEquals(60, VampirismConfig.BALANCE.vaRegenCooldown.get());
        assertEquals(80, VampirismConfig.BALANCE.viPhase1Duration.get());
        assertEquals(100, VampirismConfig.BALANCE.viMaxTotemRadius.get());
        assertEquals(0.7, VampirismConfig.BALANCE.vpBloodExhaustionFactor.get());
        assertEquals(1.5, VampirismConfig.BALANCE.vpPlayerBloodSaturation.get());
        assertEquals(120, VampirismConfig.BALANCE.vpNeonatalDuration.get());
        assertFalse(VampirismConfig.BALANCE.itApplicableOilArmorReverse.get());
        assertFalse(VampirismConfig.BALANCE.itApplicableOilPickaxeReverse.get());
        assertFalse(VampirismConfig.BALANCE.itApplicableOilSwordReverse.get());
        assertTrue(VampirismConfig.SERVER.disableFangInfection.get());

        VampirismConfig.resetServerSettings();
        assertEquals(50.0, VampirismConfig.BALANCE.vaTeleportMaxDistance.get());
        assertEquals(0.025f, VampirismConfig.BALANCE.vaBatFlightSpeed.get());
        assertEquals(32, VampirismConfig.SERVER.sunscreenBeaconDistance.get());
    }

    @Test
    void commonSettingsLoadTheVillageProcessorProbability() throws Exception {
        VampirismConfig.loadCommonSettings(tempDir);
        Path commonFile = tempDir.resolve("vampirism-common.properties");
        String commonDefaults = Files.readString(commonFile);
        assertTrue(commonDefaults.contains("villageTotemFactionChance=0.6"));
        assertTrue(commonDefaults.contains("Forge key: common.village.totemWeight"));
        assertTrue(commonDefaults.contains("Forge key: common-server.autoConvertGlassBottles"));
        Files.writeString(commonFile, "umbrella=true\nautoConvertGlassBottles=false\n"
                + "villageTotemFactionChance=0\nvillageTotemWeight=0\n");
        VampirismConfig.loadCommonSettings(tempDir);
        assertTrue(VampirismConfig.COMMON.umbrella.get());
        assertFalse(VampirismConfig.COMMON.autoConvertGlassBottles.get());
        assertEquals(0.0, VampirismConfig.COMMON.villageTotemFactionChance.get());
        assertEquals(0, VampirismConfig.COMMON.villageTotemWeight.get());
        VampirismConfig.loadCommonSettings(tempDir);
        assertEquals(0.0, VampirismConfig.COMMON.villageTotemFactionChance.get());
    }

    @Test
    void clientSettingsLoadTheExistingHudConsumersAndForgeDefaults() throws Exception {
        VampirismConfig.loadClientSettings(tempDir);
        Path clientFile = tempDir.resolve("vampirism-client.properties");
        String current = Files.readString(clientFile);
        assertTrue(current.contains("guiLevelOffsetY=47"));
        assertTrue(current.contains("overrideGuiSkillButtonX=125"));
        assertTrue(current.contains("renderVampireEyes=true"));
        assertTrue(current.contains("Forge key: client.gui.levelOffsetY"));
        assertTrue(current.contains("Forge key: client.render.vampireEyes"));

        Files.writeString(clientFile, "guiLevelOffsetX=-250\nguiLevelOffsetY=270\n"
                + "guiSkillButton=false\noverrideGuiSkillButtonX=2147483647\n"
                + "overrideGuiSkillButtonY=-2147483648\nrenderVampireEyes=false\n");
        VampirismConfig.loadClientSettings(tempDir);
        assertEquals(-250, VampirismConfig.CLIENT.guiLevelOffsetX.get());
        assertEquals(270, VampirismConfig.CLIENT.guiLevelOffsetY.get());
        assertFalse(VampirismConfig.CLIENT.guiSkillButton.get());
        assertEquals(Integer.MAX_VALUE, VampirismConfig.CLIENT.overrideGuiSkillButtonX.get());
        assertEquals(Integer.MIN_VALUE, VampirismConfig.CLIENT.overrideGuiSkillButtonY.get());
        assertFalse(VampirismConfig.CLIENT.renderVampireEyes.get());

        Files.writeString(clientFile, "guiLevelOffsetX=251\nrenderVampireEyes=maybe\n guiSkillButton = true\n");
        VampirismConfig.loadClientSettings(tempDir);
        assertEquals(0, VampirismConfig.CLIENT.guiLevelOffsetX.get());
        assertTrue(VampirismConfig.CLIENT.guiSkillButton.get());
        assertTrue(VampirismConfig.CLIENT.renderVampireEyes.get());
    }

    private static ConfigSetting<Boolean> bool(String key, boolean value) {
        return ConfigSetting.bool(key, "test", key, "test", "restart", new VampirismConfig.ConfigValue<>(value));
    }

    private static ConfigSetting<Integer> integer(String key, int value) {
        return ConfigSetting.integer(key, "test", key, "test", "inclusive [0, 10]", "restart",
                new VampirismConfig.ConfigValue<>(value), 0, 10);
    }

    private static void assertGeneratedSettings(Path file, List<ConfigSetting<?>> settings) throws Exception {
        Properties properties = ConfigPropertiesFile.parse(Files.readAllBytes(file));
        Set<String> keys = new java.util.HashSet<>();
        for (ConfigSetting<?> setting : settings) {
            assertTrue(keys.add(setting.key()), "duplicate schema key " + setting.key());
            assertEquals(setting.formatDefault(), properties.getProperty(setting.key()),
                    "generated config must contain declared default for " + setting.key());
        }
    }

    private static boolean startsWith(byte[] value, byte[] prefix) {
        if (value.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) if (value[i] != prefix[i]) return false;
        return true;
    }
}
