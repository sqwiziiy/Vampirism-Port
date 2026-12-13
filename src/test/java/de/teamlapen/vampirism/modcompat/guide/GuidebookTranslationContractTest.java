package de.teamlapen.vampirism.modcompat.guide;

import net.minecraft.client.StringSplitter;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuidebookTranslationContractTest {
    private static final String TITLE_KEY = "guide.vampirism.vampire.title";
    private static final String BODY_KEY = "guide.vampirism.overview.intro.text";
    private static final Pattern FORMAT_TOKEN = Pattern.compile("%(?:(\\d+)\\$)?([sd%])");

    @Test
    void productionComponentsResolveInEnglishAndRussianAndRemainLiveAcrossReload() throws Exception {
        Language english = loadLanguage("en_us");
        Language russian = loadLanguage("ru_ru");
        Language previous = Language.getInstance();
        try {
            Component title = GuideBook.translateComponent(TITLE_KEY);
            assertTrue(title.getContents() instanceof TranslatableContents);

            Language.inject(english);
            String englishTitle = title.getString();
            assertEquals(english.getOrDefault(TITLE_KEY), englishTitle);
            assertFalse(englishTitle.equals(TITLE_KEY));

            Language.inject(russian);
            String russianTitle = title.getString();
            assertEquals(russian.getOrDefault(TITLE_KEY), russianTitle);
            assertNotEquals(englishTitle, russianTitle);
        } finally {
            Language.inject(previous);
        }
    }

    @Test
    void translatedPageAndWrappedFragmentsFollowLanguageReloadWithoutRawKeys() throws Exception {
        Language english = loadLanguage("en_us");
        Language russian = loadLanguage("ru_ru");
        Language previous = Language.getInstance();
        try {
            Component pageBody = GuideBook.translateComponent(BODY_KEY);
            Language.inject(english);
            assertEquals(english.getOrDefault(BODY_KEY), pageBody.getString());
            assertFalse(pageBody.getString().contains(BODY_KEY));

            String wrappedEnglish = wrap(pageBody);
            Language.inject(russian);
            assertEquals(russian.getOrDefault(BODY_KEY), pageBody.getString());
            String wrappedRussian = wrap(pageBody);
            assertNotEquals(wrappedEnglish, wrappedRussian);
            assertEquals(withoutWhitespace(russian.getOrDefault(BODY_KEY)), withoutWhitespace(wrappedRussian));
            assertFalse(wrappedRussian.contains(BODY_KEY));
        } finally {
            Language.inject(previous);
        }
    }

    @Test
    void formattedComponentsKeepArgumentsAndNewlinesForTheActiveLanguage() throws Exception {
        Language english = loadLanguage("en_us");
        Language previous = Language.getInstance();
        try {
            Language.inject(english);
            Component formatted = GuideBook.translateComponent("guide.vampirism.vampire.getting_started.blood", Component.literal("CONTROL"));
            assertTrue(formatted.getString().contains("CONTROL"));
            assertTrue(formatted.getString().contains("\n"));
            assertFalse(formatted.getString().contains("\\n"));
        } finally {
            Language.inject(previous);
        }
    }

    @Test
    void vampireBloodBottleDescriptionSubstitutesAllThreeProductionArguments() throws Exception {
        Language russian = loadLanguage("ru_ru");
        Language previous = Language.getInstance();
        try {
            Language.inject(russian);
            Component description = GuideBook.translateComponent(
                    "guide.vampirism.items.vampire_blood_bottle.text",
                    Component.literal("Обычный вампир"),
                    Component.literal("Сильный вампир"),
                    Component.literal("Кол"));
            String rendered = description.getString();
            assertTrue(rendered.contains("Обычный вампир"));
            assertTrue(rendered.contains("Сильный вампир"));
            assertTrue(rendered.contains("Кол"));
            assertFalse(rendered.contains("%s"));

            Path source = Path.of(System.getProperty("guidebookLocalQaRoot", "src"),
                    System.getProperty("guidebookLocalQaRoot") == null
                            ? "guidebook/java/de/teamlapen/vampirism/modcompat/guide/GuideBook.java"
                            : "java/de/teamlapen/vampirism/modcompat/guide/GuideBook.java");
            String guideBookSource = Files.readString(source);
            assertTrue(guideBookSource.contains("helper.info(ModItems.VAMPIRE_BLOOD_BOTTLE).setFormats(\n"
                    + "                translateComponent(ModEntities.VAMPIRE.getDescriptionId()),\n"
                    + "                translateComponent(ModEntities.ADVANCED_VAMPIRE.getDescriptionId()),\n"
                    + "                loc(ModItems.STAKE)).build(entries);"));
        } finally {
            Language.inject(previous);
        }
    }

    @Test
    void ordinaryBloodBottleDescriptionResolvesFromTheGuideLocales() throws Exception {
        String key = "guide.vampirism.items.blood_bottle.text";
        for (String code : List.of("en_us", "ru_ru")) {
            Language language = loadLanguage(code);
            Language previous = Language.getInstance();
            try {
                Language.inject(language);
                String rendered = GuideBook.translateComponent(key).getString();
                assertEquals(language.getOrDefault(key), rendered);
                assertFalse(rendered.contains(key));
                assertFalse(rendered.isBlank());
                Path source = Path.of(System.getProperty("guidebookLocalQaRoot", "src"),
                        System.getProperty("guidebookLocalQaRoot") == null
                                ? "guidebook/java/de/teamlapen/vampirism/modcompat/guide/GuideBook.java"
                                : "java/de/teamlapen/vampirism/modcompat/guide/GuideBook.java");
                String guideBookSource = Files.readString(source);
                assertTrue(guideBookSource.contains("helper.info(false, BloodBottleItem.getStackWithDamage(BloodBottleItem.AMOUNT)).build(entries);"),
                        "the ordinary registered Blood Bottle remains a separate active entry");
                if (code.equals("ru_ru")) {
                    assertTrue(rendered.contains("панели быстрого доступа"));
                    assertTrue(rendered.contains("Стеклянные бутылки"));
                }
            } finally {
                Language.inject(previous);
            }
        }
    }

    @Test
    void everyActiveParameterizedGuideValueRendersAllSentinelArgumentsInBothLocales() throws Exception {
        Path root = Path.of(System.getProperty("guidebookLocalQaRoot", "src"));
        Path activeKeys = System.getProperty("guidebookLocalQaRoot") == null
                ? root.resolve("test/resources/guidebook-active-keys.txt")
                : root.resolve("test/guidebook-active-keys.txt");
        List<String> keys = Files.readAllLines(activeKeys).stream().filter(line -> !line.isBlank()).toList();
        for (String code : List.of("en_us", "ru_ru")) {
            Language language = loadLanguage(code);
            Language previous = Language.getInstance();
            try {
                Language.inject(language);
                for (String key : keys) {
                    String pattern = language.getOrDefault(key);
                    Object[] args = sentinelArguments(pattern);
                    if (args.length == 0) continue;
                    String expected = String.format(Locale.ROOT, pattern, args);
                    String rendered = Component.translatable(key, args).getString();
                    assertEquals(expected, rendered, code + " argument order/count: " + key);
                    assertFalse(FORMAT_TOKEN.matcher(rendered).find(), code + " unresolved format: " + key);
                    for (int i = 0; i < args.length; i++) {
                        if (args[i] instanceof String sentinel) {
                            assertTrue(rendered.contains(sentinel), code + " missing argument " + (i + 1) + ": " + key);
                        }
                    }
                }
            } finally {
                Language.inject(previous);
            }
        }
    }

    @Test
    void nestedTranslatedNamesAndNumericArgumentsRemainComponents() throws Exception {
        for (String code : List.of("en_us", "ru_ru")) {
            Language language = loadLanguage(code);
            Language previous = Language.getInstance();
            try {
                Language.inject(language);
                String nestedKey = "guide.vampirism.vampire.getting_started.blood";
                String nestedName = language.getOrDefault("guide.vampirism.controls.suck_key");
                String nestedRendered = GuideBook.translateComponent(nestedKey,
                        Component.translatable("guide.vampirism.controls.suck_key")).getString();
                assertTrue(nestedRendered.contains(nestedName), code + " nested translated control key");

                String numericKey = "guide.vampirism.hunter.leveling.train1.text";
                String numericPattern = language.getOrDefault(numericKey);
                Integer[] numbers = {17, 29, 43};
                String expected = String.format(Locale.ROOT, numericPattern, (Object[]) numbers);
                assertEquals(expected, GuideBook.translateComponent(numericKey, (Object[]) numbers).getString(),
                        code + " numeric argument positions");
                String source = Files.readString(Path.of(System.getProperty("guidebookLocalQaRoot", "src"),
                        System.getProperty("guidebookLocalQaRoot") == null
                                ? "guidebook/java/de/teamlapen/vampirism/modcompat/guide/GuideBook.java"
                                : "java/de/teamlapen/vampirism/modcompat/guide/GuideBook.java"));
                assertTrue(source.contains("translateComponent(base + \"leveling.train1.text\", HunterLeveling.getBasicHunterRequirements().stream().map(HunterLeveling.BasicHunterRequirement::vampireBloodAmount).toArray())"),
                        "the three numeric arguments come from current HunterLeveling requirements");
            } finally {
                Language.inject(previous);
            }
        }
    }

    @Test
    void referencedItemBlockAndEntityNamesResolveFromBothConsumerLocales() throws Exception {
        List<String> keys = new ArrayList<>();
        keys.addAll(Files.readAllLines(Path.of("src/test/resources/guidebook-item-name-keys.txt")));
        keys.addAll(Files.readAllLines(Path.of("src/test/resources/guidebook-entity-name-keys.txt")));
        for (String code : List.of("en_us", "ru_ru")) {
            Language language = loadLanguage(code);
            Language previous = Language.getInstance();
            try {
                Language.inject(language);
                for (String key : keys) {
                    if (key.isBlank()) continue;
                    String rendered = Component.translatable(key).getString();
                    assertEquals(language.getOrDefault(key), rendered, code + " display name " + key);
                    assertFalse(rendered.equals(key), code + " unresolved display name " + key);
                }
            } finally {
                Language.inject(previous);
            }
        }
    }

    @Test
    void externallyOwnedLiteralComponentKeysResolveFromTheirOwningModInBothLocales() throws Exception {
        List<String> keys = Files.readAllLines(Path.of("src/test/resources/guidebook-external-translation-keys.txt"))
                .stream().filter(line -> !line.isBlank()).toList();
        for (String code : List.of("en_us", "ru_ru")) {
            Language language = loadLanguage(code);
            Language previous = Language.getInstance();
            try {
                Language.inject(language);
                for (String key : keys) {
                    assertTrue(language.has(key), code + " missing owner translation " + key);
                    String pattern = language.getOrDefault(key);
                    Object[] args = sentinelArguments(pattern);
                    String expected = args.length == 0 ? pattern : String.format(Locale.ROOT, pattern, args);
                    String rendered = Component.translatable(key, args).getString();
                    assertEquals(expected, rendered, code + " owner component " + key);
                    assertFalse(rendered.equals(key), code + " unresolved owner key " + key);
                }
            } finally {
                Language.inject(previous);
            }
        }
    }

    private static Object[] sentinelArguments(String pattern) {
        Matcher matcher = FORMAT_TOKEN.matcher(pattern);
        List<String> types = new ArrayList<>();
        int nextIndex = 0;
        while (matcher.find()) {
            String type = matcher.group(2);
            if (type.equals("%")) continue;
            int index = matcher.group(1) == null ? ++nextIndex : Integer.parseInt(matcher.group(1));
            while (types.size() < index) types.add("s");
            if (type.equals("d")) types.set(index - 1, "d");
        }
        Object[] args = new Object[types.size()];
        for (int i = 0; i < args.length; i++) {
            args[i] = types.get(i).equals("d") ? 1300 + i : "SENTINEL_ARG_" + (i + 1);
        }
        return args;
    }

    private static String withoutWhitespace(String text) {
        return text.replaceAll("\\s+", "");
    }

    private static String wrap(FormattedText text) {
        StringSplitter splitter = new StringSplitter((codePoint, style) -> 1.0F);
        return FormattedText.composite(splitter.splitLines(text, 24, Style.EMPTY)).getString();
    }

    private static Language loadLanguage(String code) throws Exception {
        Map<String, String> translations = new HashMap<>();
        for (String namespace : List.of("vampirismguide", "vampirism", "guideapi_vp")) {
            String resource = "/assets/" + namespace + "/lang/" + code + ".json";
            try (InputStream input = GuidebookTranslationContractTest.class.getResourceAsStream(resource)) {
                if (input == null) throw new IllegalStateException("Missing locale resource " + resource);
                Language.loadFromJson(input, translations::put);
            }
        }
        return new TestLanguage(translations);
    }

    private static final class TestLanguage extends Language {
        private final Map<String, String> translations;

        private TestLanguage(Map<String, String> translations) {
            this.translations = translations;
        }

        @Override
        public String getOrDefault(String key, String fallback) {
            return translations.getOrDefault(key, fallback);
        }

        @Override
        public boolean has(String key) {
            return translations.containsKey(key);
        }

        @Override
        public boolean isDefaultRightToLeft() {
            return false;
        }

        @Override
        public FormattedCharSequence getVisualOrder(FormattedText text) {
            return FormattedCharSequence.forward(text.getString(), Style.EMPTY);
        }
    }
}
