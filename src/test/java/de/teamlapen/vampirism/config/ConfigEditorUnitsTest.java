package de.teamlapen.vampirism.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static de.teamlapen.vampirism.config.ConfigEditorUnits.Unit;
import static org.junit.jupiter.api.Assertions.*;

class ConfigEditorUnitsTest {
    private static List<ConfigSetting<?>> all() {
        return java.util.stream.Stream.of(ConfigEditorSchema.client(), ConfigEditorSchema.common(), ConfigEditorSchema.server())
                .flatMap(List::stream).toList();
    }

    private static ConfigSetting<?> setting(String key) {
        return all().stream().filter(s -> s.key().equals(key)).findFirst().orElseThrow();
    }

    private static Unit unit(String key) {
        return ConfigEditorUnits.forSetting(setting(key));
    }

    @Test
    void allAndOnlyNumericPropertiesHaveExplicitAssessedUnits() {
        int numeric = 0;
        Set<Unit> seen = EnumSet.noneOf(Unit.class);
        for (ConfigSetting<?> setting : all()) {
            String before = setting.formatCurrent();
            String defaultValue = setting.formatDefault();
            Unit unit = ConfigEditorUnits.forSetting(setting);
            seen.add(unit);
            switch (setting.kind()) {
                case INTEGER, DECIMAL -> {
                    assertNotEquals(Unit.NONE, unit, setting.key());
                    numeric++;
                }
                default -> assertEquals(Unit.NONE, unit, setting.key());
            }
            assertEquals(defaultValue, setting.normalize(defaultValue), setting.key());
            assertEquals(before, setting.formatCurrent(), "units must not change actual config " + setting.key());
        }
        assertEquals(227, all().size());
        assertEquals(146, numeric);
        assertEquals(EnumSet.allOf(Unit.class), seen);
    }

    @Test
    void noGuessingFallbackForUnclassifiedNumericFields() {
        ConfigSetting<Integer> unknown = ConfigSetting.integer("unknownCooldownSeconds", "test", "test",
                "test", "inclusive [0, 1000]", "test", new VampirismConfig.ConfigValue<>(120), 0, 1000);
        assertThrows(IllegalArgumentException.class, () -> ConfigEditorUnits.forSetting(unknown));
    }

    @Test
    void nominalSecondsRawTicksAndLordCooldownAdditionsStayDistinct() {
        assertEquals(Unit.SECONDS, unit("balance.laLordAttackSpeedDuration"));
        assertEquals(Unit.SECONDS, unit("balance.laLordSpeedDuration"));
        assertEquals(Unit.COOLDOWN_EXTRA_TICKS, unit("balance.laLordAttackSpeedCooldown"));
        assertEquals(Unit.COOLDOWN_EXTRA_TICKS, unit("balance.laLordSpeedCooldown"));
        assertEquals("120", setting("balance.laLordAttackSpeedCooldown").formatDefault());
        assertEquals("120", setting("balance.laLordAttackSpeedCooldown").normalize("120"));
        assertEquals("30", setting("balance.laLordAttackSpeedDuration").formatDefault());
        // Other raw-tick and seconds fields share similar suffixes: no suffix-based inference.
        assertEquals(Unit.TICKS, unit("balance.haAwarenessDuration"));
        assertEquals(Unit.TICKS, unit("balance.haPotionResistanceCooldown"));
        assertEquals(Unit.SECONDS, unit("balance.vaDisguiseCooldown"));
        assertEquals(Unit.SECONDS, unit("balance.vaFreezeDurationSeconds"));
        assertEquals(Unit.TICKS, unit("balance.miResourceCooldown"));
        assertEquals(Unit.MINUTES, unit("balance.taskDurationDedicatedServer"));
    }

    @Test
    void rawFractionsLiteralPercentAndMultipliersRemainUnconverted() {
        assertEquals(Unit.PERCENT, unit("balance.vpMaxYellowBorderPercentage"));
        assertEquals(Unit.PERCENT, unit("balance.eaHealAmount"));
        assertEquals(Unit.FRACTION, unit("balance.vsSwordFinisherMaxHealth"));
        assertEquals(Unit.FRACTION_CHANGE, unit("balance.hsSmallAttackSpeedModifier"));
        assertEquals(Unit.FRACTION_CHANGE, unit("balance.vpSpeedMaxMod"));
        assertEquals(Unit.MULTIPLIER, unit("balance.vsNeonatalReduction"));
        assertEquals(Unit.FOG_FACTOR_BONUS, unit("balance.vrVistaMod"));
        assertEquals(Unit.BLOOD_PER_CHARGE, unit("balance.vrBloodChargeSpeedMod"));
        assertEquals("0.25", setting("balance.vsSwordFinisherMaxHealth").normalize("0.25"));
        assertEquals("25", setting("balance.eaHealAmount").normalize("25"));
        assertThrows(IllegalArgumentException.class, () -> setting("balance.vsSwordFinisherMaxHealth").normalize("25"));
        assertEquals(0.0, setting("balance.vsSwordFinisherMaxHealth").min());
        assertEquals(1.0, setting("balance.vsSwordFinisherMaxHealth").max());
        assertEquals("1600", setting("balance.vsBloodVisionDistanceSq").normalize("1600"));
        assertEquals(Unit.BLOCKS_SQUARED, unit("balance.vsBloodVisionDistanceSq"));
        assertEquals(Unit.BLOCKS, unit("balance.vaTeleportMaxDistance"));
        assertEquals(Unit.GUI_PIXELS, unit("guiLevelOffsetY"));
        assertEquals(Unit.CAPTURE_SECONDS, unit("balance.viPhase1Duration"));
        assertEquals(Unit.CAPTURE_SECONDS, unit("balance.viForceTargetTime"));
        assertEquals(Unit.RAID_PROBABILITY, unit("balance.viRandomRaidChance"));
        assertEquals(Unit.PROBABILITY, unit("villageTotemFactionChance"));
    }

    @Test
    void everyUnitHasLocalizedLabelAndMeaningAndCorrectedLegacyDescriptions() throws Exception {
        for (String locale : List.of("en_us", "ru_ru")) {
            JsonObject strings = JsonParser.parseString(Files.readString(
                    Path.of("src/main/resources/assets/vampirism/lang", locale + ".json"))).getAsJsonObject();
            for (Unit unit : Unit.values()) {
                if (unit == Unit.NONE) continue;
                String prefix = "gui.vampirism.config.unit." + unit.id();
                assertFalse(strings.get(prefix).getAsString().isBlank(), locale + " " + prefix);
                assertFalse(strings.get(prefix + ".detail").getAsString().isBlank(), locale + " " + prefix + ".detail");
            }
            String prefix = "gui.vampirism.config.setting.balance.";
            String cooldown = strings.get(prefix + "laLordAttackSpeedCooldown.description").getAsString();
            String capture = strings.get(prefix + "viPhase1Duration.description").getAsString();
            String raid = strings.get(prefix + "viRandomRaidChance.description").getAsString();
            assertTrue(cooldown.contains(locale.equals("en_us") ? "ticks" : "тики"));
            assertTrue(capture.contains("20"));
            assertTrue(raid.contains("20"));
            assertFalse(capture.contains("half-second") || capture.contains("полусекунд"));
        }
    }
}
