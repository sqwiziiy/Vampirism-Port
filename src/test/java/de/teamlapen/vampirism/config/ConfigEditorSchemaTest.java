package de.teamlapen.vampirism.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ConfigEditorSchemaTest {
    @TempDir Path temp;

    @AfterEach
    void reset() {
        VampirismConfig.loadClientSettings(temp.resolve("reset-client"));
        VampirismConfig.loadCommonSettings(temp.resolve("reset-common"));
        VampirismConfig.resetServerSettings();
    }

    private static ConfigSetting<?> setting(List<ConfigSetting<?>> schema, String key) {
        return schema.stream().filter(s -> s.key().equals(key)).findFirst().orElseThrow();
    }

    private static void assertGeneratedExactly(Path file, List<ConfigSetting<?>> schema) throws Exception {
        Properties generated = ConfigPropertiesFile.parse(Files.readAllBytes(file));
        Set<String> names = new HashSet<>();
        for (ConfigSetting<?> s : schema) {
            assertTrue(names.add(s.key()), () -> "duplicate key: " + s.key());
            assertEquals(s.formatDefault(), generated.getProperty(s.key()), s.key());
            assertEquals(s.formatDefault(), s.normalize(s.formatDefault()), s.key());
        }
        assertEquals(generated.stringPropertyNames(), names, "schema keys differ from actual file");
        assertThrows(UnsupportedOperationException.class, () -> schema.clear());
        assertEquals(schema.stream().sorted(Comparator.comparing((ConfigSetting<?> s) -> s.group()).thenComparing(ConfigSetting::key)).toList(),
                schema, "groups/keys should be ordered for the editor");
    }

    @Test
    void matchesEveryNewlyGeneratedRuntimeFileKeyAndDefault() throws Exception {
        VampirismConfig.loadClientSettings(temp);
        VampirismConfig.loadCommonSettings(temp);
        VampirismConfig.loadServerSettings(temp);
        assertGeneratedExactly(temp.resolve("vampirism-client.properties"), ConfigEditorSchema.client());
        assertGeneratedExactly(temp.resolve("vampirism-common.properties"), ConfigEditorSchema.common());
        assertGeneratedExactly(temp.resolve("serverconfig/vampirism-server.properties"), ConfigEditorSchema.server());
        assertEquals(10, ConfigEditorSchema.client().size());
        assertEquals(6, ConfigEditorSchema.common().size());
        assertEquals(211, ConfigEditorSchema.server().size());
    }

    @Test
    void exposesEveryPersistedHolderOnceAndNoTransientOrNonPersistedHolder() throws Exception {
        // Independent holder inventory: the only non-persisted fields are the two synchronized
        // client values and three hardcoded balance holders in this version. No phantom controls.
        Field holder = ConfigSetting.class.getDeclaredField("value");
        holder.setAccessible(true);
        Map<Object, String> exposed = new java.util.IdentityHashMap<>();
        for (List<ConfigSetting<?>> schema : List.of(ConfigEditorSchema.client(), ConfigEditorSchema.common(), ConfigEditorSchema.server())) {
            for (ConfigSetting<?> setting : schema) {
                Object value = holder.get(setting);
                assertNull(exposed.put(value, setting.key()), () -> "duplicate holder: " + setting.key());
            }
        }
        Set<String> notPersisted = Set.of("serverUnlockAllSkills", "serverSwordFinisherThresholdPercent", "vsDbnoReduction", "haDisguiseInvisibleSQ", "vaRageDuration");
        Set<String> foundExcluded = new HashSet<>();
        int count = 0;
        for (Object config : List.of(VampirismConfig.CLIENT, VampirismConfig.COMMON, VampirismConfig.SERVER, VampirismConfig.BALANCE)) {
            for (Field field : config.getClass().getFields()) {
                if (field.getType() != VampirismConfig.ConfigValue.class) continue;
                if (notPersisted.contains(field.getName())) {
                    assertFalse(exposed.containsKey(field.get(config)), field.getName());
                    foundExcluded.add(field.getName());
                } else {
                    assertNotNull(exposed.get(field.get(config)), field.getName());
                    count++;
                }
            }
        }
        assertEquals(notPersisted, foundExcluded);
        assertEquals(count, exposed.size());
    }

    @Test
    void canonicalKeysMapToOriginalAliasHoldersAndParserTypes() {
        List<ConfigSetting<?>> server = ConfigEditorSchema.server();
        Map<String, String> aliases = Map.of(
                "balance.vaDarkBloodProjectileCooldownSeconds", "balance.vaDarkBloodProjectileCooldown",
                "balance.vaHissingCooldownSeconds", "balance.vaHissingCooldown",
                "balance.vaJumpBoostCooldownSeconds", "balance.vaJumpBoostCooldown",
                "balance.vaJumpBoostDurationSeconds", "balance.vaJumpBoostDuration",
                "balance.vaFreezeCooldownSeconds", "balance.vaFreezeCooldown",
                "balance.vaFreezeDurationSeconds", "balance.vaFreezeDuration",
                "balance.vrDarkBloodProjectileAOERangeSquared", "balance.vrDarkBloodProjectileAOERange",
                "allSkillsAtMaxLevel", "unlockAllSkills",
                "fireVulnerabilityMod", "vpFireVulnerabilityMod",
                "dbnoDurationSeconds", "vpDbnoDurationSeconds");
        aliases.forEach((canonical, holderName) -> {
            assertNotNull(setting(server, canonical));
            assertTrue(server.stream().noneMatch(s -> s.key().equals(holderName)), holderName);
        });

        ConfigSetting<?> teleport = setting(server, "balance.vaTeleportMaxDistance");
        assertEquals(ConfigSetting.Kind.INTEGER, teleport.kind());
        assertEquals("70", teleport.normalize("  +70 "));
        assertThrows(IllegalArgumentException.class, () -> teleport.normalize("70.0"));

        ConfigSetting<?> bat = setting(server, "balance.vaBatFlightSpeed");
        assertEquals(ConfigSetting.Kind.DECIMAL, bat.kind());
        assertEquals("0.1", bat.normalize("0.10000"));
        assertThrows(IllegalArgumentException.class, () -> bat.normalize("NaN"));
        // Preserve the existing float holder's strict rounded-range checks.
        assertThrows(IllegalArgumentException.class, () -> bat.normalize("0.20001"));

        ConfigSetting<?> imob = setting(server, "entitiesIMob");
        assertEquals(ConfigSetting.Kind.ENUM, imob.kind());
        assertEquals(List.of("ALWAYS_IMOB", "NEVER_IMOB", "SMART"), imob.choices());
        assertEquals("NEVER_IMOB", imob.normalize("never_imob"));
        assertThrows(IllegalArgumentException.class, () -> imob.normalize("unknown"));
    }

    @Test
    void exposesLegacyIntegerAndDecimalRangesWithoutChangingParser() {
        List<ConfigSetting<?>> server = ConfigEditorSchema.server();
        assertBounds(server, "dbnoDurationSeconds", 1, 1000, "0", "1001", "60", "60");
        assertBounds(server, "fireVulnerabilityMod", 0.1, Double.MAX_VALUE, "0.01", "Infinity", "0.1", "0.1");
        assertBounds(server, "balance.vaDarkBloodProjectileCooldownSeconds", 0.05, 1000, "0.0499", "1000.0001", "1", "1");
        assertBounds(server, "balance.vaJumpBoostDurationSeconds", 10, Integer.MAX_VALUE, "9", "2147483648", "2147483647", "2147483647");
        assertBounds(server, "balance.vsJumpBoost", -1, 5, "-2", "6", "5", "5");
        assertBounds(server, "balance.vsBloodThirstReduction1", -1, 0, "-1.001", "0.01", "-1.000", "-1.0");
        assertBounds(server, "balance.vaFreezeDurationSeconds", 1, 30, "0", "31", "30", "30");
        assertBounds(server, "balance.vrDarkBloodProjectileAOERangeSquared", 0, Integer.MAX_VALUE, "-1", "2147483648", "0", "0");
        assertBounds(ConfigEditorSchema.client(), "overrideGuiSkillButtonX", Integer.MIN_VALUE, Integer.MAX_VALUE,
                "-2147483649", "2147483648", "-2147483648", "-2147483648");
    }

    private static void assertBounds(List<ConfigSetting<?>> schema, String key, double lower, double upper,
                                     String invalidLow, String invalidHigh, String valid, String canonical) {
        ConfigSetting<?> setting = setting(schema, key);
        assertEquals(lower, setting.min(), key);
        assertEquals(upper, setting.max(), key);
        assertEquals(canonical, setting.normalize(valid), key);
        assertThrows(IllegalArgumentException.class, () -> setting.normalize(invalidLow), key);
        assertThrows(IllegalArgumentException.class, () -> setting.normalize(invalidHigh), key);
    }

    @Test
    void preservesDifferentCommaListSyntaxesAndDeduplication() {
        ConfigSetting<?> damage = setting(ConfigEditorSchema.server(), "immortalFromDamageSources");
        assertEquals(ConfigSetting.Kind.TEXT, damage.kind());
        assertEquals("lightningBolt,explosion.player,mob", damage.normalize("lightningBolt, explosion.player,mob,mob"));
        for (String invalid : List.of("", " ", "minecraft:fall", "mob,", "mob,,fall", "mob fall"))
            assertThrows(IllegalArgumentException.class, () -> damage.normalize(invalid));
        ConfigSetting<?> resources = setting(ConfigEditorSchema.server(), "blacklistedBloodEntity");
        assertEquals("", resources.normalize(" "));
        assertEquals("minecraft:cow,mod:entity", resources.normalize("minecraft:cow, mod:entity,minecraft:cow"));
        for (String invalid : List.of("cow", "minecraft:Cow", "minecraft:cow,", "minecraft:cow,,mod:entity"))
            assertThrows(IllegalArgumentException.class, () -> resources.normalize(invalid));
    }

    @Test
    void editorNormalizesWithoutMutatingRuntimeAndEveryNormalizedValueLoads() throws Exception {
        // Change every file-backed setting simultaneously using the descriptor and then call the original
        // runtime readers. Verify that every value survives and that validation alone did not set a holder.
        checkRoundTrip(ConfigEditorSchema.client(), temp.resolve("vampirism-client.properties"), () -> VampirismConfig.loadClientSettings(temp));
        checkRoundTrip(ConfigEditorSchema.common(), temp.resolve("vampirism-common.properties"), () -> VampirismConfig.loadCommonSettings(temp));
        checkRoundTrip(ConfigEditorSchema.server(), temp.resolve("serverconfig/vampirism-server.properties"), () -> VampirismConfig.loadServerSettings(temp));
    }

    private static void checkRoundTrip(List<ConfigSetting<?>> schema, Path file, Runnable load) throws Exception {
        load.run();
        Map<String, String> original = new HashMap<>();
        Map<String, String> expected = new HashMap<>();
        List<String> lines = new ArrayList<>();
        for (ConfigSetting<?> setting : schema) {
            String before = setting.formatCurrent();
            original.put(setting.key(), before);
            String candidate = switch (setting.kind()) {
                case BOOLEAN -> Boolean.toString(!Boolean.parseBoolean(before));
                case INTEGER -> before.equals(Integer.toString((int) setting.min()))
                        ? Integer.toString((int) setting.max()) : Integer.toString((int) setting.min());
                case DECIMAL -> {
                    // The single float holder has legacy rounding at the upper boundary.
                    // Test it with an explicit representable interior value.
                    if (setting.key().equals("balance.vaBatFlightSpeed")) yield "0.1";
                    yield before.equals(Double.toString(setting.min())) ? Double.toString(setting.max()) : Double.toString(setting.min());
                }
                case ENUM -> setting.choices().stream().filter(c -> !c.equals(before)).findFirst().orElseThrow();
                case TEXT -> setting.key().equals("immortalFromDamageSources") ? "fall,mob" : "test:example";
            };
            String normalized = setting.normalize(candidate);
            assertEquals(normalized, setting.normalize(normalized), setting.key());
            assertEquals(before, setting.formatCurrent(), "normalization must not mutate " + setting.key());
            expected.put(setting.key(), normalized);
            lines.add(setting.key() + "=" + normalized);
        }
        Files.createDirectories(file.getParent());
        Files.write(file, lines);
        load.run();
        for (ConfigSetting<?> setting : schema) {
            assertEquals(expected.get(setting.key()), setting.formatCurrent(), setting.key());
            assertNotEquals(original.get(setting.key()), setting.formatCurrent(), "test should actually change " + setting.key());
        }
    }

    @Test
    void metadataAlwaysHasSafeEditorTypeAndStrictValidation() {
        for (List<ConfigSetting<?>> schema : List.of(ConfigEditorSchema.client(), ConfigEditorSchema.common(), ConfigEditorSchema.server())) {
            for (ConfigSetting<?> s : schema) {
                assertFalse(s.description().isBlank(), s.key());
                assertFalse(s.group().isBlank(), s.key());
                assertFalse(s.range().isBlank(), s.key());
                assertFalse(s.restartScope().isBlank(), s.key());
                assertThrows(IllegalArgumentException.class, () -> s.normalize(null), s.key());
                switch (s.kind()) {
                    case INTEGER, DECIMAL -> {
                        assertTrue(Double.isFinite(s.min()) && Double.isFinite(s.max()), s.key());
                        assertTrue(s.min() <= s.max(), s.key());
                        assertTrue(s.choices().isEmpty(), s.key());
                        assertThrows(IllegalArgumentException.class, () -> s.normalize("NaN"), s.key());
                        assertThrows(IllegalArgumentException.class, () -> s.normalize("Infinity"), s.key());
                    }
                    case BOOLEAN -> {
                        assertEquals("true", s.normalize(" TRUE "), s.key());
                        assertEquals("false", s.normalize("FALSE"), s.key());
                        assertThrows(IllegalArgumentException.class, () -> s.normalize("1"), s.key());
                    }
                    case ENUM -> {
                        assertFalse(s.choices().isEmpty(), s.key());
                        assertTrue(s.choices().contains(s.formatDefault()), s.key());
                    }
                    case TEXT -> assertTrue(s.choices().isEmpty(), s.key());
                }
            }
        }
    }
}
