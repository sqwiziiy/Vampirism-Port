package de.teamlapen.vampirism.client.gui.overlay;

import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.util.Helper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * Renders the Vampirism blood bar in place of the vanilla food bar for vampire players.
 *
 * <p>Phase 11K: driven by GuiMixin (not HudRenderCallback) so Y-position is correct
 * and the bar remains visible when chat/inventory is open.
 *
 * <p>The blood bar uses the same 10-slot layout as the vanilla food bar (right side of HUD).
 * It draws from {@code vampirism:textures/gui/icons.png} using the same UV offsets as Forge:
 * <ul>
 *   <li>U=0  — empty-container background</li>
 *   <li>U=9  — filled blood-drop foreground</li>
 *   <li>U=18 — half blood-drop foreground</li>
 *   <li>V=0  — normal (within the base 20 blood range)</li>
 *   <li>V=9  — extended (above 20 blood, for the overflow row)</li>
 * </ul>
 */
@Environment(EnvType.CLIENT)
public final class BloodBarOverlay {

    private static final ResourceLocation ICONS =
            new ResourceLocation("vampirism", "textures/gui/icons.png");

    private BloodBarOverlay() {}

    /**
     * Called from {@link de.teamlapen.vampirism.mixin.client.GuiMixin} in place of the
     * vanilla food-bar rendering.
     *
     * @param graphics the GuiGraphics from renderPlayerHealth
     * @param top      the Y coordinate of the food-bar row (height - gui.rightHeight)
     */
    public static void renderInGui(@NotNull GuiGraphics graphics, int top) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive()) return;
        if (!Helper.isVampire(mc.player)) return;
        if (!mc.gameMode.canHurtPlayer()) return;

        VampirePlayer.getOpt(mc.player).map(VampirePlayer::getBloodStats).ifPresent(stats -> {
            int blood    = stats.getBloodLevel();
            int maxBlood = stats.getMaxBlood();

            // Extended blood (above-20 overflow row)
            int blood2    = blood    - 20;
            int maxBlood2 = maxBlood - 20;

            int left = mc.getWindow().getGuiScaledWidth() / 2 + 91;

            for (int i = 0; i < 10; ++i) {
                int idx = i * 2 + 1;
                int x   = left - i * 8 - 9;

                // Background (empty container)
                graphics.blit(ICONS, x, top, 0, idx <= maxBlood2 ? 9 : 0, 9, 9);

                // Foreground (filled drops)
                if (idx < blood) {
                    // Full drop
                    graphics.blit(ICONS, x, top, 9, idx < blood2 ? 9 : 0, 9, 9);
                    if (idx == blood2) {
                        // Half-extended drop on boundary
                        graphics.blit(ICONS, x, top, 18, 9, 9, 9);
                    }
                } else if (idx == blood) {
                    // Half drop
                    graphics.blit(ICONS, x, top, 18, 0, 9, 9);
                }
            }
        });
    }
}
