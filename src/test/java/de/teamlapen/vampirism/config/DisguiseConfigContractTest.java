package de.teamlapen.vampirism.config;

import org.apache.logging.log4j.LogManager;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.StringReader;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DisguiseConfigContractTest {
    @Test
    void disguiseOptionsAreFileBackedWithImmersiveDefaultsAndIndependentDisplayScopes() {
        List<ConfigSetting<?>> balance = VampirismConfigSettings.serverBalanceFileBacked();
        Set<String> balanceKeys = balance.stream().map(ConfigSetting::key).collect(Collectors.toSet());
        assertTrue(balanceKeys.containsAll(Set.of(
                "balance.vaDisguiseInfinite",
                "balance.vaDisguiseMobsTreatAsHuman",
                "balance.vaDisguiseSuppressMovementSpeed",
                "balance.vaDisguiseSuppressAttackDamage",
                "balance.vaDisguiseSuppressAttackSpeed",
                "balance.vaDisguiseSuppressNaturalArmor")));

        assertEquals("false", find(balance, "balance.vaDisguiseInfinite").formatDefault());
        for (String key : Set.of("balance.vaDisguiseMobsTreatAsHuman",
                "balance.vaDisguiseSuppressMovementSpeed", "balance.vaDisguiseSuppressAttackDamage",
                "balance.vaDisguiseSuppressAttackSpeed", "balance.vaDisguiseSuppressNaturalArmor")) {
            ConfigSetting<?> setting = balance.stream().filter(candidate -> candidate.key().equals(key)).findFirst().orElseThrow();
            assertEquals("true", setting.formatDefault(), key + " uses the owner-approved Immersive default");
            assertTrue(setting.restartScope().contains("per-world server config"), key + " is server-owned");
        }

        List<String> displayKeys = VampirismConfigSettings.server().stream().map(ConfigSetting::key).toList();
        assertTrue(displayKeys.containsAll(List.of("chatFactionColorMode", "chatFactionPrefixMode",
                "chatLordPrefixMode", "tabFactionColorMode", "tabFactionPrefixMode", "tabLordPrefixMode")));
        assertEquals("LEGACY", find(VampirismConfigSettings.server(), "chatFactionColorMode").formatDefault());
        assertEquals("NEVER", find(VampirismConfigSettings.server(), "chatFactionPrefixMode").formatDefault());
        assertEquals("NEVER", find(VampirismConfigSettings.server(), "tabFactionColorMode").formatDefault());

        ConfigSetting<?> cooldown = find(balance, "balance.vaDisguiseCooldown");
        assertEquals("inclusive [0, 10000]", cooldown.range());
        assertEquals("60", cooldown.formatDefault());
    }

    @Test
    void newAndPartialServerConfigsUseImmersiveDefaultsButKeepExplicitValuesAcrossReloads() throws Exception {
        Path worldRoot = Files.createTempDirectory("vampirism-disguise-config-");
        Path config = worldRoot.resolve("serverconfig").resolve("vampirism-server.properties");
        List<String> behaviorKeys = List.of(
                "balance.vaDisguiseMobsTreatAsHuman",
                "balance.vaDisguiseSuppressMovementSpeed",
                "balance.vaDisguiseSuppressAttackDamage",
                "balance.vaDisguiseSuppressAttackSpeed",
                "balance.vaDisguiseSuppressNaturalArmor");
        try {
            VampirismConfig.loadServerSettings(worldRoot);
            assertDisguiseBehaviorDefaults(true);
            String initial = Files.readString(config);
            for (String key : behaviorKeys) assertTrue(initial.contains(key + "=true"), key + " was written with its schema default");

            String legacyPartial = "# owner settings\n"
                    + "balance.vaDisguiseMobsTreatAsHuman=false\n"
                    + "balance.vaDisguiseSuppressMovementSpeed=true\n"
                    + "balance.vaDisguiseSuppressAttackDamage=false\n";
            Files.writeString(config, legacyPartial);
            VampirismConfig.loadServerSettings(worldRoot);
            assertFalse(VampirismConfig.BALANCE.vaDisguiseMobsTreatAsHuman.get());
            assertTrue(VampirismConfig.BALANCE.vaDisguiseSuppressMovementSpeed.get());
            assertFalse(VampirismConfig.BALANCE.vaDisguiseSuppressAttackDamage.get());
            assertTrue(VampirismConfig.BALANCE.vaDisguiseSuppressAttackSpeed.get());
            assertTrue(VampirismConfig.BALANCE.vaDisguiseSuppressNaturalArmor.get());
            String migrated = Files.readString(config);
            assertTrue(migrated.startsWith(legacyPartial), "migration appends without rewriting the existing prefix");

            VampirismConfig.loadServerSettings(worldRoot);
            assertEquals(migrated, Files.readString(config), "a second load does not append duplicate keys");
            assertFalse(VampirismConfig.BALANCE.vaDisguiseMobsTreatAsHuman.get());
            assertTrue(VampirismConfig.BALANCE.vaDisguiseSuppressMovementSpeed.get());
            assertFalse(VampirismConfig.BALANCE.vaDisguiseSuppressAttackDamage.get());
            assertTrue(VampirismConfig.BALANCE.vaDisguiseSuppressAttackSpeed.get());
            assertTrue(VampirismConfig.BALANCE.vaDisguiseSuppressNaturalArmor.get());
        } finally {
            VampirismConfig.resetServerSettings();
            try (var paths = Files.walk(worldRoot)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (java.io.IOException ignored) { }
                });
            }
        }
    }

    private static void assertDisguiseBehaviorDefaults(boolean expected) {
        assertEquals(expected, VampirismConfig.BALANCE.vaDisguiseMobsTreatAsHuman.get());
        assertEquals(expected, VampirismConfig.BALANCE.vaDisguiseSuppressMovementSpeed.get());
        assertEquals(expected, VampirismConfig.BALANCE.vaDisguiseSuppressAttackDamage.get());
        assertEquals(expected, VampirismConfig.BALANCE.vaDisguiseSuppressAttackSpeed.get());
        assertEquals(expected, VampirismConfig.BALANCE.vaDisguiseSuppressNaturalArmor.get());
        assertTrue(VampirismConfig.BALANCE.vaDisguiseEnabled.get());
        assertEquals(60, VampirismConfig.BALANCE.vaDisguiseDuration.get());
        assertEquals(60, VampirismConfig.BALANCE.vaDisguiseCooldown.get());
        assertFalse(VampirismConfig.BALANCE.vaDisguiseInfinite.get());
    }

    @Test
    void readmeDisguisePresetsUseRecognizedServerConfigKeysAndValues() throws Exception {
        String readme = Files.readString(Path.of("README.md"));
        int start = readme.indexOf("### Disguise presets");
        int end = readme.indexOf("## Support", start);
        assertTrue(start >= 0 && end > start, "the public README contains a bounded disguise preset section");
        String section = readme.substring(start, end);
        assertTrue(section.contains("Older partial config files receive `true` only for these five keys when they are first added"));
        assertTrue(section.contains("a saved `false` remains `false`"));
        assertTrue(section.contains("The five behavior keys are independent of the six optional chat/TAB display modes."));
        Matcher matcher = Pattern.compile("```properties\\R(.*?)\\R```", Pattern.DOTALL).matcher(section);
        List<Properties> presets = new java.util.ArrayList<>();
        while (matcher.find()) {
            Properties values = new Properties();
            values.load(new StringReader(matcher.group(1)));
            presets.add(values);
        }
        assertEquals(3, presets.size(), "Classic, Immersive and all-hidden display examples remain copy-ready properties");

        Map<String, String> balanceClassic = Map.of(
                "balance.vaDisguiseMobsTreatAsHuman", "false",
                "balance.vaDisguiseSuppressMovementSpeed", "false",
                "balance.vaDisguiseSuppressAttackDamage", "false",
                "balance.vaDisguiseSuppressAttackSpeed", "false",
                "balance.vaDisguiseSuppressNaturalArmor", "false");
        Map<String, String> balanceImmersive = Map.of(
                "balance.vaDisguiseMobsTreatAsHuman", "true",
                "balance.vaDisguiseSuppressMovementSpeed", "true",
                "balance.vaDisguiseSuppressAttackDamage", "true",
                "balance.vaDisguiseSuppressAttackSpeed", "true",
                "balance.vaDisguiseSuppressNaturalArmor", "true");
        Map<String, String> displayClassic = Map.of(
                "chatFactionColorMode", "LEGACY", "chatFactionPrefixMode", "NEVER",
                "chatLordPrefixMode", "LEGACY", "tabFactionColorMode", "NEVER",
                "tabFactionPrefixMode", "NEVER", "tabLordPrefixMode", "NEVER");
        Map<String, String> displayImmersive = Map.of(
                "chatFactionColorMode", "HIDE_WHEN_DISGUISED",
                "chatFactionPrefixMode", "HIDE_WHEN_DISGUISED",
                "chatLordPrefixMode", "HIDE_WHEN_DISGUISED",
                "tabFactionColorMode", "HIDE_WHEN_DISGUISED",
                "tabFactionPrefixMode", "HIDE_WHEN_DISGUISED",
                "tabLordPrefixMode", "HIDE_WHEN_DISGUISED");
        assertEquals(balanceClassic, propertiesFor(presets.get(0), balanceClassic.keySet()));
        assertEquals(displayClassic, propertiesFor(presets.get(0), displayClassic.keySet()));
        assertEquals(balanceImmersive, propertiesFor(presets.get(1), balanceImmersive.keySet()));
        assertEquals(displayImmersive, propertiesFor(presets.get(1), displayImmersive.keySet()));
        Set<String> allDisplayKeys = displayClassic.keySet();
        assertEquals(Set.of(
                "balance.vaDisguiseMobsTreatAsHuman", "balance.vaDisguiseSuppressMovementSpeed",
                "balance.vaDisguiseSuppressAttackDamage", "balance.vaDisguiseSuppressAttackSpeed",
                "balance.vaDisguiseSuppressNaturalArmor", "chatFactionColorMode", "chatFactionPrefixMode",
                "chatLordPrefixMode", "tabFactionColorMode", "tabFactionPrefixMode", "tabLordPrefixMode"),
                presets.get(0).stringPropertyNames(), "Classic contains exactly its five behavior flags and six display modes");
        assertEquals(Set.of(
                "balance.vaDisguiseMobsTreatAsHuman", "balance.vaDisguiseSuppressMovementSpeed",
                "balance.vaDisguiseSuppressAttackDamage", "balance.vaDisguiseSuppressAttackSpeed",
                "balance.vaDisguiseSuppressNaturalArmor", "chatFactionColorMode", "chatFactionPrefixMode",
                "chatLordPrefixMode", "tabFactionColorMode", "tabFactionPrefixMode", "tabLordPrefixMode"),
                presets.get(1).stringPropertyNames(), "Immersive contains exactly its five behavior flags and six display modes");
        assertEquals(Set.of("chatFactionColorMode", "chatFactionPrefixMode", "chatLordPrefixMode",
                        "tabFactionColorMode", "tabFactionPrefixMode", "tabLordPrefixMode"),
                presets.get(2).stringPropertyNames(), "the all-hidden alternative contains only the six display modes");
        assertEquals(Map.of("chatFactionColorMode", "NEVER", "chatFactionPrefixMode", "NEVER",
                        "chatLordPrefixMode", "NEVER", "tabFactionColorMode", "NEVER",
                        "tabFactionPrefixMode", "NEVER", "tabLordPrefixMode", "NEVER"),
                propertiesFor(presets.get(2), allDisplayKeys));

        List<ConfigSetting<?>> schema = new java.util.ArrayList<>(VampirismConfigSettings.serverBalanceFileBacked());
        schema.addAll(VampirismConfigSettings.server());
        for (Properties preset : presets) {
            for (String key : preset.stringPropertyNames()) {
                ConfigSetting<?> setting = find(schema, key);
                assertNotNull(setting, key + " is declared in the typed server config schema");
                String value = preset.getProperty(key);
                if (setting.range().equals("true or false")) {
                    assertTrue(value.equals("true") || value.equals("false"), key + " is a valid boolean");
                } else {
                    assertTrue(List.of(setting.range().split(",\\s*")).contains(value),
                            key + " uses a declared value from " + setting.range());
                }
            }
        }

        ConfigSetting<?> enabled = find(schema, "balance.vaDisguiseEnabled");
        ConfigSetting<?> duration = find(schema, "balance.vaDisguiseDuration");
        ConfigSetting<?> infinite = find(schema, "balance.vaDisguiseInfinite");
        ConfigSetting<?> cooldown = find(schema, "balance.vaDisguiseCooldown");
        assertEquals("true", enabled.formatDefault());
        assertEquals("60", duration.formatDefault());
        assertEquals("inclusive [1, 10000]", duration.range());
        assertEquals("false", infinite.formatDefault());
        assertEquals("60", cooldown.formatDefault());
        assertEquals("inclusive [0, 10000]", cooldown.range());
    }

    private static Map<String, String> propertiesFor(Properties properties, Set<String> keys) {
        java.util.Map<String, String> result = new java.util.HashMap<>();
        for (String key : keys) result.put(key, properties.getProperty(key));
        return result;
    }

    @Test
    void disguiseCooldownAcceptsZeroAndRejectsNegativeWithoutChangingTheDefault() {
        ConfigSetting<Integer> cooldown = (ConfigSetting<Integer>) find(
                VampirismConfigSettings.serverBalanceFileBacked(), "balance.vaDisguiseCooldown");
        VampirismConfig.BALANCE.vaDisguiseCooldown.reset();
        try {
            Properties zero = new Properties();
            zero.setProperty(cooldown.key(), "0");
            cooldown.load(zero, Path.of("disposable-test-config.properties"), LogManager.getLogger(getClass()));
            assertEquals(0, VampirismConfig.BALANCE.vaDisguiseCooldown.get());

            Properties invalid = new Properties();
            invalid.setProperty(cooldown.key(), "-1");
            cooldown.load(invalid, Path.of("disposable-test-config.properties"), LogManager.getLogger(getClass()));
            assertEquals(60, VampirismConfig.BALANCE.vaDisguiseCooldown.get());
        } finally {
            VampirismConfig.BALANCE.vaDisguiseCooldown.reset();
        }
    }

    private static ConfigSetting<?> find(List<ConfigSetting<?>> settings, String key) {
        return settings.stream().filter(setting -> setting.key().equals(key)).findFirst().orElseThrow();
    }
}
