package de.teamlapen.vampirism.client.gui.overlay;

import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.client.renderer.ServerVisualConfig;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.GameType;
import org.jetbrains.annotations.NotNull;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forge-style vampire screen overlays for rage and sun exposure.
 */
@Environment(EnvType.CLIENT)
public final class RageOverlay {
    private static final Logger LOGGER = LoggerFactory.getLogger(RageOverlay.class);

    private RageOverlay() {
    }

    public static void register() {
        HudRenderCallback.EVENT.register((graphics, tickDelta) -> render(graphics));
    }

    private static void render(@NotNull GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        
        if (player == null || minecraft.level == null || minecraft.options.hideGui || !VampirismConfig.CLIENT.renderScreenOverlay.get()) {
            debugOverlay(minecraft, null, false, 0F, player == null ? "SKIP_REASON=NO_PLAYER" : minecraft.level == null ? "SKIP_REASON=NO_LEVEL" : minecraft.options.hideGui ? "SKIP_REASON=HUD_HIDDEN" : "SKIP_REASON=CONFIG_DISABLED");
            return;
        }
        
        if (!minecraft.options.getCameraType().isFirstPerson()
                || minecraft.gameMode == null
                || minecraft.gameMode.getPlayerMode() == GameType.SPECTATOR) {
            debugOverlay(minecraft, null, false, 0F, !minecraft.options.getCameraType().isFirstPerson() ? "SKIP_REASON=NOT_FIRST_PERSON" : minecraft.gameMode == null ? "SKIP_REASON=NO_GAMEMODE" : "SKIP_REASON=SPECTATOR");
            return;
        }

        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player);
        if (vampire == null) {
            debugOverlay(minecraft, null, false, 0F, "SKIP_REASON=NO_VAMPIRE_PLAYER");
            return;
        }
        
        boolean rageActive = isRageActive(vampire);
        float ragePercentage = getRagePercentage(vampire);
        if (rageActive) {
            debugOverlay(minecraft, vampire, true, ragePercentage, "RENDER_RED_RAGE");
            renderBorder(graphics, 100, 0xFFF00000);
            return;
        }

        int sunPercentage = vampire.getTicksInSun() / 2;
        if (sunPercentage <= 0) {
            debugOverlay(minecraft, vampire, false, ragePercentage, "SKIP_REASON=NO_RAGE_NO_SUN");
            return;
        }

        MobEffectInstance sunscreen = player.getEffect(ModEffects.SUNSCREEN.get());
        if (sunscreen != null && sunscreen.getAmplifier() >= 5) {
            debugOverlay(minecraft, vampire, false, ragePercentage, "SKIP_REASON=SUNSCREEN_FULL");
            return;
        }
        if (player.getAbilities().instabuild || (sunscreen != null && sunscreen.getAmplifier() >= 3)) {
            sunPercentage = Math.min(10, sunPercentage);
        }
        sunPercentage = Mth.clamp(sunPercentage, 0, ServerVisualConfig.maxYellowBorderPercent());
        if (sunPercentage > 0) {
            debugOverlay(minecraft, vampire, false, ragePercentage, "SKIP_REASON=RENDER_YELLOW_SUN");
            renderBorder(graphics, sunPercentage, 0xFFFFF755);
        } else {
            debugOverlay(minecraft, vampire, false, ragePercentage, "SKIP_REASON=SUN_PERCENTAGE_ZERO_AFTER_CLAMP");
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean isRageActive(@NotNull IVampirePlayer vampire) {
        return VampireActions.VAMPIRE_RAGE instanceof ILastingAction<?>
                && vampire.getActionHandler().isActionActive((ILastingAction<IVampirePlayer>) VampireActions.VAMPIRE_RAGE);
    }

    @SuppressWarnings("unchecked")
    private static float getRagePercentage(@NotNull IVampirePlayer vampire) {
        return VampireActions.VAMPIRE_RAGE instanceof ILastingAction<?>
                ? vampire.getActionHandler().getPercentageForAction((ILastingAction<IVampirePlayer>) VampireActions.VAMPIRE_RAGE)
                : 0F;
    }

    private static void debugOverlay(@NotNull Minecraft minecraft, IVampirePlayer vampire, boolean rageActive, float ragePercentage, @NotNull String decision) {
        if (!ActionHandler.isActionDebugEnabled()) {
            return;
        }
        String finalDecision = decision.startsWith("SKIP_REASON") ? "SKIP_REASON" : decision;
        LOGGER.info(
                "{} side=CLIENT_OVERLAY rage_action_active={} rage_percentage={} renderScreenOverlay_config={} camera_first_person={} hud_hidden={} final_decision={} detail={}",
                ActionHandler.debugPrefix(), rageActive, ragePercentage, VampirismConfig.CLIENT.renderScreenOverlay.get(),
                minecraft.options.getCameraType().isFirstPerson(), minecraft.options.hideGui, finalDecision, decision
        );
    }

    private static void renderBorder(@NotNull GuiGraphics graphics, int percentage, int color) {
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        int borderHeight = Math.round(height / 4.0F * percentage / 100.0F);
        int borderWidth = Math.round(width / 8.0F * percentage / 100.0F);
        int transparent = color & 0x00FFFFFF;

        if (borderHeight > 0) {
            graphics.fillGradient(0, 0, width, borderHeight, color, transparent);
            graphics.fillGradient(0, height - borderHeight, width, height, transparent, color);
        }
        if (borderWidth > 0) {
            renderSideBorder(graphics, 0, borderWidth, height, color, true);
            renderSideBorder(graphics, width - borderWidth, width, height, color, false);
        }
    }

    private static void renderSideBorder(@NotNull GuiGraphics graphics, int startX, int endX, int height, int color, boolean left) {
        int width = endX - startX;
        int steps = Math.min(8, Math.max(1, width));
        int stepWidth = Math.max(1, width / steps);
        int baseAlpha = color >>> 24;
        for (int step = 0; step < steps; step++) {
            float fade = left ? 1.0F - (step / (float) steps) : (step + 1) / (float) steps;
            int alpha = Math.round(baseAlpha * fade);
            int fadedColor = (color & 0x00FFFFFF) | (alpha << 24);
            int x1 = left ? startX + step * stepWidth : Math.max(startX, endX - (steps - step) * stepWidth);
            int x2 = step == steps - 1 ? endX : Math.min(endX, x1 + stepWidth);
            if (x2 > x1) {
                graphics.fill(x1, 0, x2, height, fadedColor);
            }
        }
    }
}
