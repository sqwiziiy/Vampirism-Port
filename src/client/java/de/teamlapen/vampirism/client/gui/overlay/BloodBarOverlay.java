package de.teamlapen.vampirism.client.gui.overlay;

import de.teamlapen.vampirism.client.gui.hud.HudArt;
import de.teamlapen.vampirism.client.gui.hud.HudConfig;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.util.Helper;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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

        VampirePlayer.getOpt(mc.player).map(VampirePlayer::getBloodStats).ifPresent(stats ->
                HudArt.blood(graphics, HudConfig.edit().layout(), mc.getWindow().getGuiScaledWidth(),
                        mc.getWindow().getGuiScaledHeight(), top, stats.getBloodLevel(), stats.getMaxBlood()));
    }
}
