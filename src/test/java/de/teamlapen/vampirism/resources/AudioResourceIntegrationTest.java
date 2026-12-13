package de.teamlapen.vampirism.resources;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class AudioResourceIntegrationTest {
    private static final String AUDIO_ROOT = "assets/vampirism/sounds/";

    @Test
    void preservesExistingEventIdsAndResolvesEveryPackagedSoundFile() throws Exception {
        JsonObject sounds = json("assets/vampirism/sounds.json");
        Set<String> expectedEvents = new LinkedHashSet<>(lines("audio-parity/expected-sound-event-ids.txt"));
        assertEquals(expectedEvents, new LinkedHashSet<>(sounds.keySet()));
        assertEquals(Integer.parseInt(lines("audio-parity/expected-event-count.txt").get(0)), sounds.size());

        Set<String> referencedVampirismFiles = new TreeSet<>();
        for (String eventId : sounds.keySet()) {
            JsonArray entries = sounds.getAsJsonObject(eventId).getAsJsonArray("sounds");
            for (JsonElement element : entries) {
                String name;
                String type = "file";
                if (element.isJsonPrimitive()) {
                    name = element.getAsString();
                } else {
                    JsonObject object = element.getAsJsonObject();
                    name = object.get("name").getAsString();
                    if (object.has("type")) type = object.get("type").getAsString();
                }
                if (!type.equals("event") && name.startsWith("vampirism:")) {
                    String file = AUDIO_ROOT + name.substring("vampirism:".length()) + ".ogg";
                    assertNotNull(getClass().getClassLoader().getResource(file), eventId + " references missing " + file);
                    referencedVampirismFiles.add(file);
                }
            }
        }

        Set<String> expectedFiles = new TreeSet<>();
        List<String> expectedOggManifest = lines("audio-parity/expected-packaged-ogg.tsv");
        for (String row : expectedOggManifest.subList(1, expectedOggManifest.size())) {
            String[] fields = row.split("\\t");
            assertEquals(3, fields.length);
            String path = fields[0];
            byte[] bytes = bytes(path);
            assertEquals(Integer.parseInt(fields[1]), bytes.length, path);
            assertEquals(fields[2], sha256(bytes), path);
            expectedFiles.add(path);
        }
        assertEquals(18, expectedFiles.size());
        assertEquals(expectedFiles, referencedVampirismFiles);

        for (String path : lines("audio-parity/displaced-ogg-paths.txt")) {
            assertNull(getClass().getClassLoader().getResource(path), "Displaced legacy bytes remain packaged: " + path);
            assertFalse(referencedVampirismFiles.contains(path), "Displaced path is still referenced: " + path);
        }
    }

    @Test
    void keepsApprovedAliasesAndStreamedSoundDefinitions() throws Exception {
        JsonObject sounds = json("assets/vampirism/sounds.json");
        assertFileSound(sounds, "fx.blood_projectile_hit", "vampirism:port/fx/blood_projectile_hit");
        assertFileSound(sounds, "fx.freeze", "vampirism:port/fx/freeze");
        assertFileSound(sounds, "fx.stake", "vampirism:port/fx/stake");
        assertFileSound(sounds, "task_complete", "vampirism:port/fx/task_complete");
        JsonArray drips = sounds.getAsJsonObject("ambient.blood_dripping").getAsJsonArray("sounds");
        assertEquals(2, drips.size());
        assertEquals("vampirism:port/ambient/blood_dripping_a", name(drips.get(0)));
        assertEquals("vampirism:port/ambient/blood_dripping_b", name(drips.get(1)));
        assertTrue(drips.get(0).getAsJsonObject().get("stream").getAsBoolean());
        assertTrue(drips.get(1).getAsJsonObject().get("stream").getAsBoolean());

        assertAlias(sounds, "block.potion_table_crafting", "minecraft:block.brewing_stand.brew", false);
        assertAlias(sounds, "block.weapon_table_crafting", "minecraft:block.smithing_table.use", true);
        assertAlias(sounds, "fx.teleport_away", "minecraft:entity.enderman.teleport", false);
        assertAlias(sounds, "fx.teleport_here", "minecraft:entity.enderman.teleport", false);
        assertNull(getClass().getClassLoader().getResource(AUDIO_ROOT + "port/fx/teleport_away.ogg"));
        assertNull(getClass().getClassLoader().getResource(AUDIO_ROOT + "port/fx/teleport_here.ogg"));
    }

    @Test
    void recordsScopedCreditsAndKeepsModIdentityAndComponentLicenses() throws Exception {
        JsonObject metadata = json("fabric.mod.json");
        assertEquals("vampirism_port", metadata.get("id").getAsString());
        assertTrue(metadata.getAsJsonArray("authors").toString().contains("Mentality (sqwiziiy)"));
        assertTrue(metadata.getAsJsonArray("license").toString().contains("CC0-1.0"));
        assertTrue(metadata.getAsJsonArray("license").toString().contains("LicenseRef-Vampirism-CC-Sound"));
        String dedication = text("assets/vampirism/sounds/port/CC0-DEDICATION.txt");
        assertTrue(dedication.contains("any rights I hold and am legally entitled to dedicate"));
        assertEquals(6, dedication.lines().filter(line -> line.startsWith("- `assets/vampirism/sounds/port/")).count());
        assertTrue(dedication.contains("does not revoke or narrow the prior CC0 dedication"));
        assertFalse(dedication.contains("- `assets/vampirism/sounds/port/fx/teleport_away.ogg`"));
        assertFalse(dedication.contains("- `assets/vampirism/sounds/port/fx/teleport_here.ogg`"));
        String attribution = text("assets/vampirism/sounds/port/SOURCE-ATTRIBUTION.txt");
        for (String marker : new String[]{"Joseph SARDIN", "Dorian CLAIR", "1384", "1531", "2208", "2361"}) {
            assertTrue(attribution.contains(marker), marker);
        }
        assertNotNull(getClass().getClassLoader().getResource("assets/vampirism/sounds/cc/LICENSE.txt"));
        assertNotNull(getClass().getClassLoader().getResource("assets/vampirism/sounds/reserved/LICENSE.txt"));
    }

    private static void assertFileSound(JsonObject sounds, String event, String expected) {
        JsonArray entries = sounds.getAsJsonObject(event).getAsJsonArray("sounds");
        assertEquals(expected, name(entries.get(0)), event);
    }

    private static void assertAlias(JsonObject sounds, String event, String expected, boolean streamed) {
        JsonObject entry = sounds.getAsJsonObject(event).getAsJsonArray("sounds").get(0).getAsJsonObject();
        assertEquals(expected, entry.get("name").getAsString(), event);
        assertEquals("event", entry.get("type").getAsString(), event);
        assertEquals(streamed, entry.has("stream") && entry.get("stream").getAsBoolean(), event);
    }

    private static String name(JsonElement element) {
        return element.isJsonPrimitive() ? element.getAsString() : element.getAsJsonObject().get("name").getAsString();
    }

    private static JsonObject json(String path) throws Exception {
        try (InputStream input = required(path)) {
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static String text(String path) throws Exception {
        try (InputStream input = required(path)) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static byte[] bytes(String path) throws Exception {
        try (InputStream input = required(path)) {
            return input.readAllBytes();
        }
    }

    private static InputStream required(String path) {
        InputStream input = AudioResourceIntegrationTest.class.getClassLoader().getResourceAsStream(path);
        assertNotNull(input, "Missing classpath resource " + path);
        return input;
    }

    private static java.util.List<String> lines(String path) throws Exception {
        try (InputStream input = required(path); BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            return reader.lines().filter(line -> !line.isBlank()).collect(Collectors.toList());
        }
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
