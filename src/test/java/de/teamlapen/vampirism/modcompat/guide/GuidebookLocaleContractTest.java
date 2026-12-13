package de.teamlapen.vampirism.modcompat.guide;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuidebookLocaleContractTest {
    private static final Path DEFAULT_LANG = Path.of("src/guidebook/resources/assets/vampirismguide/lang");
    private static final Pattern KEY = Pattern.compile("\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"\\s*:");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:\\d+\\$)?[sd]");
    private static final Pattern FORMAT = Pattern.compile("§[0-9a-fk-or]");
    private static final Pattern RUSSIAN_LETTER = Pattern.compile("[А-Яа-яЁё]");

    @Test
    void englishAndRussianCoverTheSourceDrivenActiveKeysWithoutDuplicates() throws Exception {
        Path lang = langDirectory();
        JsonObject en = readObject(lang.resolve("en_us.json"));
        JsonObject ru = readObject(lang.resolve("ru_ru.json"));
        Set<String> audited = Files.readAllLines(activeKeyManifest()).stream()
                .filter(line -> !line.isBlank()).collect(Collectors.toSet());
        Set<String> historical = Files.readAllLines(historicalKeyManifest()).stream()
                .filter(line -> !line.isBlank()).collect(Collectors.toSet());
        Set<String> imageCaptions = activeImageCaptionKeys();

        assertEquals(5, imageCaptions.size(), "every currently visible text-image page has an active caption");
        assertTrue(audited.containsAll(imageCaptions), "active-key manifest must cover captions referenced by GuideBook source");
        Set<String> allDocumented = new HashSet<>(audited);
        allDocumented.addAll(historical);
        assertEquals(allDocumented, en.keySet());
        assertEquals(allDocumented, ru.keySet());
        assertTrue(historical.stream().allMatch(key -> key.startsWith("guide.vampirism.changelog.v1_8.")
                || key.startsWith("guide.vampirism.changelog.v1_9.")), "only upstream changelog keys are historical");
        assertTrue(audited.stream().anyMatch(key -> key.startsWith("guide.vampirism.changelog.port.")));
        assertNoDuplicateKeys(lang.resolve("en_us.json"));
        assertNoDuplicateKeys(lang.resolve("ru_ru.json"));
        assertTrue(audited.contains("guide.vampirism.items.blood_bottle.text"),
                "the ordinary Blood Bottle page is distinct from Vampire Blood Bottle");

        for (String key : audited) {
            String english = en.get(key).getAsString();
            String russian = ru.get(key).getAsString();
            assertFalse(english.isBlank(), "blank English translation: " + key);
            assertFalse(russian.isBlank(), "blank Russian translation: " + key);
            assertEquals(matches(PLACEHOLDER, english), matches(PLACEHOLDER, russian), "placeholder sequence: " + key);
            assertEquals(matches(FORMAT, english), matches(FORMAT, russian), "format sequence: " + key);
            if (imageCaptions.contains(key)) {
                assertNotEquals(english, russian, "image caption must be translated: " + key);
                assertTrue(RUSSIAN_LETTER.matcher(russian).find(), "image caption must contain Russian text: " + key);
            }
        }
    }

    @Test
    void portGuideCopyUsesTheApprovedConciseEnglishAndRussianText() throws Exception {
        JsonObject en = readObject(langDirectory().resolve("en_us.json"));
        JsonObject ru = readObject(langDirectory().resolve("ru_ru.json"));
        assertEquals("Welcome to Vampirism Port!", en.get("guide.vampirism.welcome").getAsString());
        assertEquals("Добро пожаловать в Vampirism Port!", ru.get("guide.vampirism.welcome").getAsString());
        assertEquals("Vampirism Port is an unofficial Fabric port of Vampirism for Minecraft 1.20.1. Port developer: Mentality (sqwiziiy).",
                en.get("guide.vampirism.overview.intro.text").getAsString());
        assertEquals("Vampirism Port — неофициальный порт Vampirism для Fabric и Minecraft 1.20.1. Разработчик порта: Mentality (sqwiziiy).",
                ru.get("guide.vampirism.overview.intro.text").getAsString());
        for (String key : List.of("guide.vampirism.overview.support.text", "guide.vampirism.overview.dev.text",
                "guide.vampirism.changelog.port.overview.text", "guide.vampirism.changelog.port.features.text")) {
            assertFalse(en.get(key).getAsString().toLowerCase(Locale.ROOT).contains("independent"), key);
            assertFalse(ru.get(key).getAsString().toLowerCase(Locale.ROOT).contains("независим"), key);
            assertFalse(en.get(key).getAsString().contains("private"), key);
            assertFalse(ru.get(key).getAsString().contains("закрыт"), key);
        }
        assertTrue(en.get("guide.vampirism.overview.support.text").getAsString().contains("GitHub"));
        assertTrue(ru.get("guide.vampirism.overview.support.text").getAsString().contains("GitHub"));
        assertTrue(en.get("guide.vampirism.overview.trouble.text").getAsString().contains("removing personal information"));
        assertTrue(ru.get("guide.vampirism.overview.trouble.text").getAsString().contains("удалив личные данные"));
    }

    @Test
    void itemAndBlockNamesUsedByGuideEntriesHaveRussianTranslations() throws Exception {
        JsonObject en = readObject(Path.of("src/main/resources/assets/vampirism/lang/en_us.json"));
        JsonObject ru = readObject(Path.of("src/main/resources/assets/vampirism/lang/ru_ru.json"));
        for (String key : Files.readAllLines(Path.of("src/test/resources/guidebook-item-name-keys.txt"))) {
            if (!key.isBlank()) {
                assertTrue(en.has(key), "missing English item/block name " + key);
                assertTrue(ru.has(key), "missing Russian item/block name " + key);
                assertFalse(en.get(key).getAsString().isBlank(), "blank English item/block name " + key);
                assertFalse(ru.get(key).getAsString().isBlank(), "blank Russian item/block name " + key);
            }
        }
        for (String key : Files.readAllLines(Path.of("src/test/resources/guidebook-entity-name-keys.txt"))) {
            if (!key.isBlank()) {
                assertTrue(en.has(key), "missing English entity name " + key);
                assertTrue(ru.has(key), "missing Russian entity name " + key);
                assertFalse(en.get(key).getAsString().isBlank(), "blank English entity name " + key);
                assertFalse(ru.get(key).getAsString().isBlank(), "blank Russian entity name " + key);
            }
        }
    }

    @Test
    void bookHasEightCategoriesAndOnlyTheConfiguredImageSet() throws Exception {
        Path sourceFile = guideSourceRoot().resolve("de/teamlapen/vampirism/modcompat/guide/GuideBook.java");
        String source = Files.readString(sourceFile);
        assertEquals(8, occurrences(source, "categories.add(new CategoryItemStack("));
        assertTrue(source.contains("https://github.com/sqwiziiy/Vampirism-Port/issues"));
        assertTrue(source.contains("https://github.com/sqwiziiy/Vampirism-Port\""));
        assertTrue(source.contains("https://github.com/TeamLapen/Vampirism\""), "upstream stays as a credits reference");
        assertFalse(source.contains("https://www.curseforge.com/minecraft/mc-mods/vampirism-become-a-vampire"));
        assertFalse(source.contains("https://wiki.vampirism.dev/docs/wiki/troubleshooting"));
        String changelog = methodBody(source, "buildChangelog");
        assertTrue(changelog.contains("base + \"port\""));
        assertFalse(changelog.contains("buildChangelog1_8"));
        assertTrue(source.contains("public static @NotNull EntryAbstract buildChangelog1_8()"), "upstream source history remains intact");
        assertTrue(source.contains("public static EntryAbstract buildChangelog1_9()"), "upstream source history remains intact");
        assertTrue(source.contains("new ResourceLocation(\"guide.vampirism.items.hunter_intel_0\")"));
        assertFalse(source.contains("new ResourceLocation(\"guide.vampirism.items.hunter_intel\")"));
        assertFalse(source.contains("wiki#how-you-can-help"));
        assertFalse(source.contains("EntryResourceLocation"));
        assertEquals(2, occurrences(source, "new PageImage("));
        assertEquals(11, occurrences(source, "new PageTextImage("));
        assertTrue(source.contains("public ResourceLocation getModel() {\n        // Use the normal item model at guideapi_vp:vampirism-guidebook directly."));
        assertTrue(source.contains("        return null;\n    }\n}"));
        Path resourceRoot = isLocalQa() ? qaRoot().resolve("resources") : Path.of("src/guidebook/resources");
        Path itemModel = resourceRoot.resolve("assets/guideapi_vp/models/item/vampirism-guidebook.json");
        JsonObject itemModelJson = readObject(itemModel);
        assertEquals("item/generated", itemModelJson.get("parent").getAsString());
        assertEquals("vampirism:item/guidebook", itemModelJson.getAsJsonObject("textures").get("layer0").getAsString());
        Set<String> expected = Set.of("book_violet_border.png", "weapon_table_recipe.png", "alchemical_cauldron_recipe.png", "potion_table.png",
                "infusion1.png", "infusion2.png", "infusion3.png", "infusion4.png", "infusion5.png", "hunter_trainer.png", "taskscreen.png", "vampirism_menu.png", "vampire_accessories.png");
        try (var files = Files.walk(resourceRoot.resolve("assets/vampirismguide/textures"))) {
            Set<String> packagedNames = files.filter(path -> path.toString().endsWith(".png")).map(path -> path.getFileName().toString()).collect(Collectors.toSet());
            assertEquals(expected, packagedNames);
        }
        Path vampirismAssets = Path.of("src/main/resources/assets/vampirism/textures");
        for (String path : List.of("skills/vampire_forest_fog.png", "skills/neonatal_decrease.png", "skills/dbno_duration.png", "actions/hissing.png")) {
            assertTrue(Files.isRegularFile(vampirismAssets.resolve(path)), "missing existing Vampirism image " + path);
        }
    }

    @Test
    void optionalBookRecipeUsesStableIdAndGuideApiCondition() throws Exception {
        JsonObject recipe = readObject(Path.of("src/main/resources/data/vampirism/recipes/general/guidebook.json"));
        assertEquals("minecraft:crafting_shapeless", recipe.get("type").getAsString());
        assertEquals("guideapi_vp:vampirism-guidebook", recipe.getAsJsonObject("result").get("item").getAsString());
        assertEquals("vampirism:vampire_fang", recipe.getAsJsonArray("ingredients").get(0).getAsJsonObject().get("item").getAsString());
        assertEquals("minecraft:book", recipe.getAsJsonArray("ingredients").get(1).getAsJsonObject().get("item").getAsString());
        assertEquals("fabric:all_mods_loaded", recipe.getAsJsonArray("fabric:load_conditions").get(0).getAsJsonObject().get("condition").getAsString());
        assertEquals("guideapi_vp", recipe.getAsJsonArray("fabric:load_conditions").get(0).getAsJsonObject().getAsJsonArray("values").get(0).getAsString());
    }

    private static Set<String> activeImageCaptionKeys() throws Exception {
        String source = Files.readString(guideSourceRoot().resolve("de/teamlapen/vampirism/modcompat/guide/GuideBook.java"));
        Set<String> keys = new HashSet<>();

        String vampire = methodBody(source, "buildVampire");
        String vampireBase = declaredString(vampire, "base");
        collectImageCaptionKeys(vampire, "base", vampireBase, keys);

        return keys;
    }

    private static String methodBody(String source, String methodName) {
        Pattern declaration = Pattern.compile("(?m)^\\s*(?:private|public)\\s+static\\s+[^\\n]*\\b"
                + Pattern.quote(methodName) + "\\s*\\([^\\n]*\\)\\s*\\{");
        Matcher matcher = declaration.matcher(source);
        assertTrue(matcher.find(), "missing GuideBook method " + methodName);
        int open = source.indexOf('{', matcher.start());
        int depth = 1;
        for (int i = open + 1; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') depth++;
            if (c == '}' && --depth == 0) return source.substring(open + 1, i);
        }
        throw new AssertionError("unterminated GuideBook method " + methodName);
    }

    private static String declaredString(String source, String variable) {
        Matcher matcher = Pattern.compile("String\\s+" + Pattern.quote(variable) + "\\s*=\\s*\"([^\"]+)\"").matcher(source);
        assertTrue(matcher.find(), "missing source prefix " + variable);
        return matcher.group(1);
    }

    private static void collectImageCaptionKeys(String source, String variable, String prefix, Set<String> keys) {
        Pattern expression = Pattern.compile("new\\s+PageTextImage\\s*\\(\\s*translateComponent\\(\\s*"
                + Pattern.quote(variable) + "\\s*\\+\\s*\"([^\"]+)\"");
        Matcher matcher = expression.matcher(source);
        while (matcher.find()) keys.add(prefix + matcher.group(1));
    }

    private static JsonObject readObject(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static boolean isLocalQa() {
        return System.getProperty("guidebookLocalQaRoot") != null;
    }

    private static Path qaRoot() {
        return Path.of(System.getProperty("guidebookLocalQaRoot"));
    }

    private static Path langDirectory() {
        return isLocalQa() ? qaRoot().resolve("resources/assets/vampirismguide/lang") : DEFAULT_LANG;
    }

    private static Path activeKeyManifest() {
        return isLocalQa() ? qaRoot().resolve("test/guidebook-active-keys.txt") : Path.of("src/test/resources/guidebook-active-keys.txt");
    }

    private static Path historicalKeyManifest() {
        return isLocalQa() ? qaRoot().resolve("test/guidebook-historical-keys.txt") : Path.of("src/test/resources/guidebook-historical-keys.txt");
    }

    private static Path guideSourceRoot() {
        return isLocalQa() ? qaRoot().resolve("java") : Path.of("src/guidebook/java");
    }

    private static List<String> matches(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.results().map(match -> match.group()).toList();
    }

    private static void assertNoDuplicateKeys(Path path) throws Exception {
        Matcher matcher = KEY.matcher(Files.readString(path));
        Set<String> seen = new HashSet<>();
        while (matcher.find()) {
            String key = matcher.group(1);
            assertTrue(seen.add(key), "duplicate JSON key " + key + " in " + path);
        }
    }

    private static int occurrences(String text, String needle) {
        return (int) Arrays.stream(text.split(Pattern.quote(needle), -1)).count() - 1;
    }
}
