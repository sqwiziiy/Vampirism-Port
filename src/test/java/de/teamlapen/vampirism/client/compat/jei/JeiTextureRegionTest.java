package de.teamlapen.vampirism.client.compat.jei;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JeiTextureRegionTest {
    @Test
    void weaponTableForgeCropFitsThePackagedTexture() throws IOException {
        assertRegionFits("assets/vampirism/" + JeiTextureLayout.WEAPON_TABLE_PATH,
                JeiTextureLayout.WEAPON_TABLE_U, JeiTextureLayout.WEAPON_TABLE_V,
                JeiTextureLayout.WEAPON_TABLE_WIDTH, JeiTextureLayout.WEAPON_TABLE_HEIGHT);
    }

    @Test
    void blessingRecipeForgeCropFitsThePackagedTexture() throws IOException {
        assertRegionFits("assets/vampirism/" + JeiTextureLayout.BLESSING_PATH,
                JeiTextureLayout.BLESSING_U, JeiTextureLayout.BLESSING_V,
                JeiTextureLayout.BLESSING_WIDTH, JeiTextureLayout.BLESSING_HEIGHT);
    }

    private static void assertRegionFits(String resource, int u, int v, int width, int height) throws IOException {
        try (InputStream stream = JeiTextureRegionTest.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(stream, "missing JEI background resource " + resource);
            BufferedImage image = ImageIO.read(stream);
            assertNotNull(image, "invalid PNG resource " + resource);
            assertTrue(u >= 0 && v >= 0 && width > 0 && height > 0);
            assertTrue(u + width <= image.getWidth(), "crop exceeds texture width: " + resource);
            assertTrue(v + height <= image.getHeight(), "crop exceeds texture height: " + resource);
        }
    }
}
