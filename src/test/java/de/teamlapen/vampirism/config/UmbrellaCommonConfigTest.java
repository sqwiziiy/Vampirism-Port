package de.teamlapen.vampirism.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UmbrellaCommonConfigTest {
    @TempDir
    Path tempDir;

    @AfterEach
    void resetCommonConfig() {
        VampirismConfig.COMMON.umbrella.reset();
        VampirismConfig.COMMON.autoConvertGlassBottles.reset();
        VampirismConfig.COMMON.villageTotemWeight.reset();
        VampirismConfig.COMMON.villageTotemFactionChance.reset();
        VampirismConfig.COMMON.villageHunterTrainerWeight.reset();
        VampirismConfig.COMMON.villageReplaceTemples.reset();
    }

    @Test
    void missingCommonFileCreatesSafeDisabledDefault() throws IOException {
        Path config = configFile();

        VampirismConfig.loadCommonSettings(tempDir);

        assertFalse(VampirismConfig.COMMON.umbrella.get());
        assertTrue(VampirismConfig.COMMON.autoConvertGlassBottles.get());
        String generated = Files.readString(config);
        int appendedOptions = generated.indexOf("# Added missing Vampirism options");
        assertTrue(appendedOptions >= 0, "typed village settings are appended after the legacy common block");
        assertEquals("# Vampirism common options. Edit while Minecraft is stopped; changes load on next restart.\n"
                        + "# Adds the craftable umbrella recipe; existing umbrellas remain usable when disabled.\n"
                        + "# Forge key: common-server.umbrella; boolean; restart and recipe resource reload required.\n"
                        + "umbrella=false\n"
                        + "# Automatically convert empty glass bottles to blood bottles and back where supported.\n"
                        + "# Disabling this also enables the explicit blood bottle recipe.\n"
                        + "# Forge key: common-server.autoConvertGlassBottles; boolean; restart and recipe resource reload required.\n"
                        + "autoConvertGlassBottles=true\n",
                generated.substring(0, appendedOptions));
        assertTrue(generated.contains("# Forge key: common.village.totemWeight"));
        assertTrue(generated.contains("villageTotemWeight=20"));
        assertTrue(Files.readString(config).contains("villageTotemFactionChance=0.6"));
        assertTrue(generated.contains("villageHunterTrainerWeight=50"));
        assertTrue(generated.contains("villageReplaceTemples=true"));
    }

    @Test
    void readsTrueAndPreservesExistingCommentsUnknownKeysAndBytes() throws IOException {
        Files.createDirectories(configFile().getParent());
        String original = "# owner note: keep this exact\numbrella = true\nautoConvertGlassBottles = false\ncustom.unknown=value with spaces\n";
        Files.writeString(configFile(), original);

        VampirismConfig.loadCommonSettings(tempDir);

        assertTrue(VampirismConfig.COMMON.umbrella.get());
        assertFalse(VampirismConfig.COMMON.autoConvertGlassBottles.get());
        assertTrue(Files.readString(configFile()).startsWith(original));
        assertTrue(Files.readString(configFile()).contains("villageTotemWeight=20"));
    }

    @Test
    void falseMissingAndMalformedValuesFallBackSafelyAndOnlyAppendMissingKeys() throws IOException {
        Files.createDirectories(configFile().getParent());
        for (String contents : new String[]{"umbrella=false\n", "unrelated.setting=true\n", "umbrella=maybe\n"}) {
            Files.writeString(configFile(), contents);
            VampirismConfig.COMMON.umbrella.set(true);

            VampirismConfig.loadCommonSettings(tempDir);

            assertFalse(VampirismConfig.COMMON.umbrella.get(), contents);
            assertTrue(VampirismConfig.COMMON.autoConvertGlassBottles.get(), contents);
            assertTrue(Files.readString(configFile()).startsWith(contents), "existing bytes must be preserved verbatim");
            assertTrue(Files.readString(configFile()).contains("villageTotemWeight=20"), "missing supported key is appended");
        }
        Files.writeString(configFile(), "umbrella=true\nautoConvertGlassBottles=invalid\n");
        VampirismConfig.loadCommonSettings(tempDir);
        assertTrue(VampirismConfig.COMMON.umbrella.get(), "invalid auto-conversion value falls back independently");
        assertTrue(VampirismConfig.COMMON.autoConvertGlassBottles.get());
    }

    @Test
    void separateConfigDirectoriesCanSwitchTrueFalseAndBack() throws IOException {
        Path enabled = tempDir.resolve("enabled");
        Path disabled = tempDir.resolve("disabled");
        Files.createDirectories(enabled);
        Files.createDirectories(disabled);
        Files.writeString(enabled.resolve("vampirism-common.properties"), "umbrella=true\nautoConvertGlassBottles=false\n");
        Files.writeString(disabled.resolve("vampirism-common.properties"), "umbrella=false\nautoConvertGlassBottles=true\n");

        VampirismConfig.loadCommonSettings(enabled);
        assertTrue(VampirismConfig.COMMON.umbrella.get());
        assertFalse(VampirismConfig.COMMON.autoConvertGlassBottles.get());
        VampirismConfig.loadCommonSettings(disabled);
        assertFalse(VampirismConfig.COMMON.umbrella.get());
        assertTrue(VampirismConfig.COMMON.autoConvertGlassBottles.get());
        VampirismConfig.loadCommonSettings(enabled);
        assertTrue(VampirismConfig.COMMON.umbrella.get());
        assertFalse(VampirismConfig.COMMON.autoConvertGlassBottles.get());
    }

    @Test
    void ioFailureResetsToDisabledDefault() throws IOException {
        Path notDirectory = tempDir.resolve("not-a-directory");
        Files.writeString(notDirectory, "sentinel");
        VampirismConfig.COMMON.umbrella.set(true);
        VampirismConfig.COMMON.autoConvertGlassBottles.set(false);

        VampirismConfig.loadCommonSettings(notDirectory);

        assertFalse(VampirismConfig.COMMON.umbrella.get());
        assertTrue(VampirismConfig.COMMON.autoConvertGlassBottles.get());
        assertEquals("sentinel", Files.readString(notDirectory));
    }

    private Path configFile() {
        return tempDir.resolve("vampirism-common.properties");
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) if (bytes[i] != prefix[i]) return false;
        return true;
    }
}
