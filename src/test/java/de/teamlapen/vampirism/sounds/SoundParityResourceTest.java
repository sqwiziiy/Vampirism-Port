package de.teamlapen.vampirism.sounds;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundParityResourceTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Set<String> EXPECTED_FABRIC_REGISTRATIONS = Set.of(
            "ambient.blood_dripping", "ambient.forest", "ambient.mother",
            "block.blessing_music", "block.boiling", "block.grinder", "block.potion_table_crafting",
            "block.weapon_table_crafting", "entity.bat_swarm", "entity.ghost.ambient", "entity.ghost.death",
            "entity.ghost.hurt", "entity.remains.death", "entity.remains.hurt", "entity.remains_defender.ambient",
            "entity.remains_defender.death", "entity.remains_defender.hit", "entity.vampire_bite",
            "entity.vampire_feeding", "entity.vampire_scream", "fx.blood_projectile_hit", "fx.freeze",
            "fx.mother_death", "fx.stake", "fx.teleport_away", "fx.teleport_here", "item.stake", "task_complete");

    @Test
    void registeredEventsAndSoundsJsonKeysStayInSyncWithThePinnedForgeInventory() throws IOException {
        String registrations = Files.readString(Path.of("src/main/java/de/teamlapen/vampirism/core/ModSounds.java"));
        Matcher matcher = Pattern.compile("register\\(\\\"([a-z0-9_.]+)\\\"\\)").matcher(registrations);
        Set<String> actualRegistrations = new HashSet<>();
        while (matcher.find()) actualRegistrations.add(matcher.group(1));
        assertEquals(EXPECTED_FABRIC_REGISTRATIONS, actualRegistrations);

        JsonObject sounds = readSounds();
        assertEquals(EXPECTED_FABRIC_REGISTRATIONS, sounds.keySet());
        // Pinned Forge registers coffin_lid while only declaring block.coffin_lid in
        // sounds.json; retain the documented Forge mismatch instead of inventing an event.
        assertFalse(sounds.has("coffin_lid"));
        assertFalse(sounds.has("block.coffin_lid"));
        assertTrue(sounds.has("item.stake"), "legacy item.stake event remains available to old resource packs and commands");
    }

    @Test
    void activeForgeEventsResolveToTheOriginalProjectAudioAndLegacyStakeAliasesTheCanonicalEvent() throws IOException {
        JsonObject sounds = readSounds();
        assertSound(sounds, "fx.stake", "vampirism:port/fx/stake");
        assertSound(sounds, "fx.freeze", "vampirism:port/fx/freeze");
        assertSound(sounds, "block.grinder", "vampirism:cc/block/grinder");
        assertSound(sounds, "block.boiling", "vampirism:cc/block/boiling");
        assertSound(sounds, "task_complete", "vampirism:port/fx/task_complete");
        assertSound(sounds, "fx.mother_death", "vampirism:port/fx/mother_death");
        assertSound(sounds, "ambient.mother", "vampirism:port/ambient/mother");
        assertSound(sounds, "entity.remains.death", "vampirism:port/block/remains_destroyed");
        assertSound(sounds, "entity.bat_swarm", "vampirism:cc/fx/bat_swarm");
        assertSound(sounds, "entity.vampire_scream", "vampirism:port/entity/vampire_scream");
        assertSound(sounds, "entity.vampire_bite", "vampirism:cc/entity/vampire_bite");
        assertSound(sounds, "entity.vampire_bite", "vampirism:cc/entity/vampire_bite_long", 1);
        assertEventAlias(sounds, "fx.teleport_away", "minecraft:entity.enderman.teleport");
        assertEventAlias(sounds, "fx.teleport_here", "minecraft:entity.enderman.teleport");

        JsonObject alias = sounds.getAsJsonObject("item.stake");
        JsonObject aliasEntry = alias.getAsJsonArray("sounds").get(0).getAsJsonObject();
        assertEquals("vampirism:fx.stake", aliasEntry.get("name").getAsString());
        assertEquals("event", aliasEntry.get("type").getAsString());

        assertAllVampirismFileReferencesResolve(sounds);
    }

    @Test
    void retainedForgeSoundFilesAndNoticesMatchPinnedBytes() throws IOException, NoSuchAlgorithmException {
        assertFile("assets/vampirism/sounds/cc/LICENSE.txt", 1_218,
                "63e50982274502b59d819300150e95f6803b7ddb0f827275980880fcf5b4a834");
        assertFile("assets/vampirism/sounds/reserved/LICENSE.txt", 106,
                "b1a99c564d0de91b00149bf5be17298c87a1821590c6d5c5911ba084807dd28c");
        assertFile("assets/vampirism/sounds/cc/fx/bat_swarm.ogg", 72_335,
                "0973f61227f93b94b0722888623ab32d5839e1951e6f76c292494cfa77ee097c");
        assertFile("assets/vampirism/sounds/cc/entity/vampire_bite.ogg", 9_612,
                "6672cd9cfed06f7cae60d1c0986907384aaf26d840c845ebd38c86563b47764b");
        assertFile("assets/vampirism/sounds/cc/entity/vampire_bite_long.ogg", 7_944,
                "fcb313a9990c0f78bc780d6c1e27bd7d56a9adb153094a59baeaadfc30f7afee");
        // The private C1 candidate replaces displaced audio with approved port assets.
        // Their current identities and provenance are checked by AudioResourceIntegrationTest.
        assertFile("assets/vampirism/sounds/cc/block/boiling.ogg", 30_303,
                "c9ca93ed32ce80e568948515ddfabd7d4cc54eaf3970789b6f56a390e4356046");
        assertFile("assets/vampirism/sounds/cc/block/grinder.ogg", 19_899,
                "be079d4120c855a0bb3d8736233957c66e2acb68114ccbf6eac29f4dcc9c5851");
        assertFile("assets/vampirism/sounds/cc/entity/vampire_feeding.ogg", 132_788,
                "3162387d194c66763d7e948c5a40c1f76b0fce5fade4aff72bbd2a26294da981");
    }

    private static JsonObject readSounds() throws IOException {
        try (Reader reader = Files.newBufferedReader(RESOURCES.resolve("assets/vampirism/sounds.json"))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static void assertSound(JsonObject sounds, String eventId, String expected) {
        assertSound(sounds, eventId, expected, 0);
    }

    private static void assertSound(JsonObject sounds, String eventId, String expected, int index) {
        JsonArray entries = sounds.getAsJsonObject(eventId).getAsJsonArray("sounds");
        JsonElement sound = entries.get(index);
        String actual = sound.isJsonObject()
                ? sound.getAsJsonObject().get("name").getAsString()
                : sound.getAsString();
        assertEquals(expected, actual, eventId + " must use the pinned Forge resource reference");
    }

    private static void assertEventAlias(JsonObject sounds, String eventId, String expected) {
        JsonObject sound = sounds.getAsJsonObject(eventId).getAsJsonArray("sounds").get(0).getAsJsonObject();
        assertEquals(expected, sound.get("name").getAsString(), eventId);
        assertEquals("event", sound.get("type").getAsString(), eventId);
        assertEquals("subtitles.vampirism." + eventId.substring(eventId.indexOf('.') + 1),
                sounds.getAsJsonObject(eventId).get("subtitle").getAsString(), eventId);
    }

    private static void assertAllVampirismFileReferencesResolve(JsonObject sounds) {
        for (String eventId : sounds.keySet()) {
            for (JsonElement entry : sounds.getAsJsonObject(eventId).getAsJsonArray("sounds")) {
                String name = entry.isJsonObject()
                        ? entry.getAsJsonObject().get("name").getAsString()
                        : entry.getAsString();
                boolean eventReference = entry.isJsonObject() && entry.getAsJsonObject().has("type")
                        && "event".equals(entry.getAsJsonObject().get("type").getAsString());
                if (eventReference && name.startsWith("vampirism:")) {
                    assertTrue(sounds.has(name.substring("vampirism:".length())),
                            eventId + " references missing Vampirism sound event " + name);
                } else if (!eventReference && name.startsWith("vampirism:")) {
                    String soundPath = name.substring("vampirism:".length());
                    assertTrue(Files.isRegularFile(RESOURCES.resolve("assets/vampirism/sounds").resolve(soundPath + ".ogg")),
                            eventId + " references missing project OGG " + name);
                }
            }
        }
    }

    private static void assertFile(String relative, long expectedSize, String expectedSha256)
            throws IOException, NoSuchAlgorithmException {
        Path path = RESOURCES.resolve(relative);
        assertTrue(Files.isRegularFile(path), "missing pinned Forge sound resource " + relative);
        byte[] bytes = Files.readAllBytes(path);
        if (expectedSize > 0) assertEquals(expectedSize, bytes.length, relative + " byte size must match Forge");
        if (!expectedSha256.isEmpty()) {
            assertEquals(expectedSha256,
                    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),
                    relative + " SHA-256 must match pinned Forge");
        }
    }
}
