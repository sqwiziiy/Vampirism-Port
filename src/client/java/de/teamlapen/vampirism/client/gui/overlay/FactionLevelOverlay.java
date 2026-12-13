package de.teamlapen.vampirism.client.gui.overlay;

import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.config.VampirismConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Renders the faction level indicator above the XP bar.
 *
 * <p>Phase 11K initial / Phase 12A fix: driven by GuiMixin (not HudRenderCallback)
 * so the indicator is visible when the chat screen is open.
 *
 * <p>For non-lord vampires/hunters the current level number is shown.
 * For lords, the first 3 characters of the lord title are shown instead.
 * The text is drawn in the faction's colour with a 4-directional black outline.
 *
 * <p>Default position matches the Forge defaults:
 * <ul>
 *   <li>X-offset from screen centre: 0</li>
 *   <li>Y-offset from screen bottom: 47 pixels (places text just above the XP bar)</li>
 * </ul>
 */
@Environment(EnvType.CLIENT)
public final class FactionLevelOverlay {

    private FactionLevelOverlay() {}

    /**
     * Called from {@link de.teamlapen.vampirism.mixin.client.GuiMixin} at the tail of
     * {@code renderExperienceBar} so the indicator always renders alongside the vanilla XP bar.
     *
     * @param graphics the GuiGraphics for the current frame
     */
    public static void renderInGui(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive()) return;
        if (mc.player.jumpableVehicle() != null) return;
        if (mc.options.hideGui) return;
        if (mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return; // skip in creative/spectator

        FactionPlayerHandler.getOpt(mc.player).ifPresent(handler -> {
            IPlayableFaction<?> faction = handler.getCurrentFaction();
            if (faction == null) return;

            int lord = handler.getLordLevel();
            String text;
            if (lord > 0) {
                Component title = handler.getLordTitle();
                String titleStr = title != null ? title.getString() : String.valueOf(lord);
                text = titleStr.substring(0, Math.min(3, titleStr.length()));
            } else {
                text = String.valueOf(handler.getCurrentLevel());
            }

            int x = (mc.getWindow().getGuiScaledWidth() - mc.font.width(text)) / 2
                    + VampirismConfig.CLIENT.guiLevelOffsetX.get();
            int y = mc.getWindow().getGuiScaledHeight() - VampirismConfig.CLIENT.guiLevelOffsetY.get();
            int color = faction.getColor();

            // 4-directional black outline
            graphics.drawString(mc.font, text, x + 1, y, 0, false);
            graphics.drawString(mc.font, text, x - 1, y, 0, false);
            graphics.drawString(mc.font, text, x, y + 1, 0, false);
            graphics.drawString(mc.font, text, x, y - 1, 0, false);
            // Main text in faction colour
            graphics.drawString(mc.font, text, x, y, color, false);
        });
    }
}
