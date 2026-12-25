package de.teamlapen.vampirism.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTreeLocaleTest {
    private static final String[] ACTIVE_SKILL_DESCRIPTIONS = {
            "skill.vampirism.advanced_biter.desc",
            "skill.vampirism.blood_charge.desc",
            "skill.vampirism.blood_vision.desc",
            "skill.vampirism.garlic_diffuser.desc",
            "skill.vampirism.less_blood_thirst.desc",
            "skill.vampirism.water_resistance.desc"
    };
    private static final String[] ACTIVE_SCREEN_AND_ACTION_KEYS = {
            "gui.vampirism.revertback.hardcore",
            "item.vampirism.crossbow_arrow_vampire_killer.tooltip",
            "text.vampirism.action.deactivated_by_serveradmin",
            "text.vampirism.action.infect_from_behind",
            "text.vampirism.action.no_selected",
            "text.vampirism.cant_fly_day",
            "text.vampirism.cant_fly_garlic",
            "text.vampirism.minion.reset_already_base",
            "text.vampirism.minion.reset_req",
            "text.vampirism.skills.reset_in_progress",
            "text.vampirism.skills.reset_nothing"
    };

    @Test
    void activeRussianSkillDescriptionsAndScreenLabelsArePresentAndKeepPlaceholders() throws IOException {
        JsonObject english = readLocale("en_us");
        JsonObject russian = readLocale("ru_ru");

        for (String key : ACTIVE_SKILL_DESCRIPTIONS) {
            assertTrue(english.has(key), "Missing English source description: " + key);
            assertTrue(russian.has(key), "Missing Russian skill description: " + key);
            assertNotEquals(key, russian.get(key).getAsString(), "Russian UI would show a raw key: " + key);
            assertEquals(placeholders(english.get(key).getAsString()), placeholders(russian.get(key).getAsString()),
                    "Placeholder mismatch for " + key);
        }

        for (String key : ACTIVE_SCREEN_AND_ACTION_KEYS) {
            assertTrue(english.has(key), "Missing English source text: " + key);
            assertTrue(russian.has(key), "Missing Russian screen/action text: " + key);
            assertNotEquals(key, russian.get(key).getAsString(), "Russian UI would show a raw key: " + key);
            assertEquals(placeholders(english.get(key).getAsString()), placeholders(russian.get(key).getAsString()),
                    "Placeholder mismatch for " + key);
        }

        for (String key : new String[]{"text.vampirism.skills.points_left", "text.vampirism.skills.points_left_short", "text.vampirism.skill.resetall"}) {
            assertTrue(english.has(key), "Missing English screen label: " + key);
            assertTrue(russian.has(key), "Missing Russian screen label: " + key);
            assertEquals(placeholders(english.get(key).getAsString()), placeholders(russian.get(key).getAsString()),
                    "Placeholder mismatch for " + key);
        }
        assertEquals("Очки умений: %d", russian.get("text.vampirism.skills.points_left").getAsString());
        assertEquals("Очки: %s", russian.get("text.vampirism.skills.points_left_short").getAsString());
        assertEquals("Сброс умений", russian.get("text.vampirism.skill.resetall").getAsString());
        assertEquals("Позволяет заряжать вампирский меч кровью, присев и удержав ПКМ",
                russian.get("skill.vampirism.blood_charge.desc").getAsString());
    }

    @Test
    void finisherPercentTemplateResolvesWithMinecraftTranslationFormatting() throws IOException {
        double oldThreshold = VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.get();
        try {
            VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.reset();
            VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.set(0.25);
            Component defaultDescription = VampireSkills.createSwordFinisherDescription();
            int defaultPercent = finisherPercent(defaultDescription);
            assertEquals(25, defaultPercent);

            VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.set(0.40);
            VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.set(40);
            Component overrideDescription = VampireSkills.createSwordFinisherDescription();
            int overridePercent = finisherPercent(overrideDescription);
            assertEquals(40, overridePercent);

        JsonObject russian = readLocale("ru_ru");
        JsonObject english = readLocale("en_us");
        String template = russian.get("skill.vampirism.sword_finisher.desc").getAsString();
            String resolvedDefault = Component.translatableWithFallback("test.vampirism.finisher.default", template, defaultPercent).getString();
            String resolvedOverride = Component.translatableWithFallback("test.vampirism.finisher.override", template, overridePercent).getString();
            String resolvedEnglish = Component.translatableWithFallback("test.vampirism.finisher.english",
                    english.get("skill.vampirism.sword_finisher.desc").getAsString(), defaultPercent).getString();

            assertTrue(resolvedDefault.contains("25%"), "Finisher should render the default percentage: " + resolvedDefault);
            assertTrue(resolvedOverride.contains("40%"), "Finisher should render the server override: " + resolvedOverride);
            assertTrue(!resolvedDefault.contains("%s") && !resolvedOverride.contains("%s"), "Finisher must not expose its placeholder");
            assertTrue(resolvedEnglish.contains("25 percent"), "English Finisher should render its argument: " + resolvedEnglish);
            assertEquals("Позволяет заряжать вампирский меч кровью, присев и удержав ПКМ",
                    Component.translatableWithFallback("test.vampirism.blood_charge",
                            russian.get("skill.vampirism.blood_charge.desc").getAsString()).getString());
        } finally {
            VampirismConfig.BALANCE.vsSwordFinisherMaxHealth.set(oldThreshold);
            VampirismConfig.CLIENT.serverSwordFinisherThresholdPercent.reset();
        }
    }

    private static int finisherPercent(Component description) {
        assertTrue(description.getContents() instanceof TranslatableContents,
                "Production Finisher description must remain translatable");
        Object[] args = ((TranslatableContents) description.getContents()).getArgs();
        assertEquals(1, args.length);
        assertTrue(args[0] instanceof Integer, "Forge supplies an integer percentage argument");
        return (Integer) args[0];
    }

    private static JsonObject readLocale(String locale) throws IOException {
        String path = "/assets/vampirism/lang/" + locale + ".json";
        String source;
        try (InputStream stream = SkillTreeLocaleTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing language resource " + path);
            source = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }

        try (JsonReader reader = new JsonReader(new StringReader(source))) {
            reader.setLenient(false);
            reader.beginObject();
            Set<String> seen = new HashSet<>();
            Set<String> checkedKeys = new HashSet<>(Arrays.asList(ACTIVE_SKILL_DESCRIPTIONS));
            checkedKeys.addAll(Arrays.asList(ACTIVE_SCREEN_AND_ACTION_KEYS));
            checkedKeys.add("text.vampirism.skills.points_left");
            checkedKeys.add("text.vampirism.skills.points_left_short");
            checkedKeys.add("text.vampirism.skill.resetall");
            while (reader.hasNext()) {
                String key = reader.nextName();
                if (checkedKeys.contains(key)) {
                    assertTrue(seen.add(key), "Duplicate translation key: " + key + " in " + locale);
                }
                JsonParser.parseReader(reader);
            }
            reader.endObject();
            assertEquals(JsonToken.END_DOCUMENT, reader.peek(), "Unexpected trailing JSON in " + locale);
        }
        return JsonParser.parseString(source).getAsJsonObject();
    }

    private static List<String> placeholders(String value) {
        Matcher matcher = Pattern.compile("%(?:\\d+\\$)?[sd]").matcher(value);
        List<String> result = new ArrayList<>();
        while (matcher.find()) {
            result.add(matcher.group());
        }
        return result;
    }
}
