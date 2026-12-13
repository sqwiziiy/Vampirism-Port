package de.teamlapen.vampirism.modcompat.guide;

import net.minecraft.client.gui.GuiGraphics;

/** Small shape-only recipe slots; avoids redistributing upstream GUI textures excluded by CODE_LICENSE. */
public final class GuideBookRenderUtil {
    private GuideBookRenderUtil() { }

    public static void drawSlot(GuiGraphics graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF202020);
        graphics.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
        graphics.fill(x + 1, y + 1, x + 15, y + 15, 0xFF373737);
    }
}
