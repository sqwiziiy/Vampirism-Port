package de.teamlapen.vampirism.villager;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillagerProfessionTextureResourceTest {
    private static final Map<String, TexturePair> PROFESSIONS = Map.of(
            "hunter_expert", new TexturePair(
                    "d764a27682476e754e238461f60235a31b51cb29f6e598375ec528fd63f606be",
                    "fe2449bc6ab95a862d574dd71461605ae3525b399242e391ac97d07a160da647"),
            "priest", new TexturePair(
                    "36e08dfce39c9124e3e5204261096ef9c97dc6f92be9b95914922defb4e83dc0",
                    "36e08dfce39c9124e3e5204261096ef9c97dc6f92be9b95914922defb4e83dc0"),
            "vampire_expert", new TexturePair(
                    "aca545a33723d41f39d666b25939e1378f45e68aa06c12b9a5482c334491c1b3",
                    "aca545a33723d41f39d666b25939e1378f45e68aa06c12b9a5482c334491c1b3"));

    @Test
    void everyCustomProfessionHasForgePixelExactNormalAndZombieLayers() throws Exception {
        for (var entry : PROFESSIONS.entrySet()) {
            String profession = entry.getKey();
            assertForgeTexture("villager", profession, entry.getValue().normalSha256());
            assertForgeTexture("zombie_villager", profession, entry.getValue().zombieSha256());
        }
    }

    private static void assertForgeTexture(String entityLayer, String profession, String expectedSha256) throws Exception {
        String path = "assets/vampirism/textures/entity/" + entityLayer + "/profession/" + profession + ".png";
        try (InputStream stream = VillagerProfessionTextureResourceTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream, "Missing vanilla VillagerProfessionLayer resource " + path);
            byte[] bytes = stream.readAllBytes();
            var image = ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            assertNotNull(image, "Invalid PNG at " + path);
            assertEquals(64, image.getWidth(), path);
            assertEquals(64, image.getHeight(), path);
            assertTrue(image.getColorModel().hasAlpha(), path + " must retain the profession overlay alpha channel");
            assertEquals(expectedSha256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),
                    path + " must remain byte-identical to the pinned Forge 1.20.1 asset");
        }
    }

    private record TexturePair(String normalSha256, String zombieSha256) {
    }
}
