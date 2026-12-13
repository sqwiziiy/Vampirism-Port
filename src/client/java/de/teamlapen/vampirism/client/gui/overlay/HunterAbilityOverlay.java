package de.teamlapen.vampirism.client.gui.overlay;

import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayerSpecialAttribute;
import de.teamlapen.vampirism.entity.player.hunter.actions.HunterActions;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forge-style hunter ability screen-border overlay with Hotfix3 diagnostics.
 */
@Environment(EnvType.CLIENT)
public final class HunterAbilityOverlay {

    private static final Logger LOGGER = LoggerFactory.getLogger(HunterAbilityOverlay.class);
    private static final boolean ABILITY_DEBUG = Boolean.getBoolean("vampirism.abilityDebug");
    private static final int DISGUISE_COLOR = 0xff111111;
    private static final int AWARENESS_COLOR = 0x80ba1836;
    private static final ForceMode FORCE_MODE = ForceMode.fromProperty(System.getProperty("vampirism.forceHunterAbilityOverlay", ""));
    private static final HunterAbilityOverlay INSTANCE = new HunterAbilityOverlay();

    private int screenPercentage = 0;
    private int screenColor = 0;
    private String selectedBranch = "none";
    private long frame = 0;
    private boolean worldMissingLogged = false;

    private HunterAbilityOverlay() {
    }

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(INSTANCE::onClientTick);
        HudRenderCallback.EVENT.register((graphics, tickDelta) -> INSTANCE.render(graphics));
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] hunter_overlay_registration path=VampirismModFabricClient/HudRenderCallback/ClientTickEvents");
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] hunter_overlay_render_pipeline method=HudRenderCallback/gui_graphics visible_assumption=forced_mode_draws_direct_fills");
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] hunter_overlay_force_mode mode={}", FORCE_MODE.id);
        }
    }

    private void onClientTick(@NotNull Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || !player.isAlive()) {
            if (!worldMissingLogged) {
                clearAll("world_unload");
                worldMissingLogged = true;
            }
            return;
        }
        worldMissingLogged = false;

        if (FORCE_MODE != ForceMode.NONE) {
            selectedBranch = "force_" + FORCE_MODE.id;
            return;
        }

        var hunterComponent = VampirismComponentKeys.HUNTER_PLAYER.getNullable(player);
        boolean hunterExists = hunterComponent instanceof HunterPlayer;
        if (!hunterExists) {
            fadeInactive("no_hunter_component");
            return;
        }

        HunterPlayer hunter = (HunterPlayer) hunterComponent;
        hunter.onClientTick();

        boolean actionHandlerExists = hunter.getActionHandler() != null;
        boolean disguiseActionActive = HunterActions.DISGUISE_HUNTER != null && hunter.getActionHandler().isActionActive(HunterActions.DISGUISE_HUNTER);
        boolean awarenessActionActive = isAwarenessActionActive(hunter);
        HunterPlayerSpecialAttribute attrs = hunter.getSpecialAttributes();
        boolean disguised = attrs.isDisguised();
        float disguiseProgress = attrs.getDisguiseProgress();
        boolean vampireNearby = attrs.isVampireNearby();
        float vampireNearbyProgress = attrs.getVampireNearbyProgress();
        boolean awarenessStatePresent = vampireNearby || vampireNearbyProgress > 0F;
        boolean awarenessRender = !disguised && awarenessActionActive && awarenessStatePresent;
        String awarenessReason = disguised ? "suppressed_by_disguise"
                : awarenessActionActive
                ? (awarenessStatePresent ? "active_and_nearby" : "no_target")
                : "action_inactive";

        if (disguised) {
            screenPercentage = (int) (100 * disguiseProgress);
            screenColor = DISGUISE_COLOR;
            selectedBranch = "disguise";
        } else if (awarenessRender) {
            screenPercentage = (int) (70 * vampireNearbyProgress);
            screenColor = AWARENESS_COLOR;
            selectedBranch = "awareness";
        } else {
            if (!awarenessActionActive && awarenessStatePresent) {
                attrs.clearVampireNearby();
                vampireNearby = false;
                vampireNearbyProgress = 0;
                if (ABILITY_DEBUG) {
                    LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_overlay_clear reason=action_inactive");
                }
            } else if (awarenessActionActive && !awarenessStatePresent && ABILITY_DEBUG) {
                LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_overlay_clear reason=no_target");
            }
            fadeInactive(awarenessActionActive ? "no_active_visual_state" : "action_inactive");
        }

        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_action_gate active={} nearby={} progress={} render={} reason={}",
                    awarenessActionActive, vampireNearby, vampireNearbyProgress, awarenessRender, awarenessReason);
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] disguise_runtime_values hunter_component={} action_handler={} action_active={} isDisguised={} disguiseProgress={} selected_branch={} screenPercentage={}",
                    hunterExists, actionHandlerExists, disguiseActionActive, disguised, disguiseProgress, selectedBranch, screenPercentage);
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_runtime_values hunter_component={} action_active={} isVampireNearby={} vampireNearbyProgress={} selected_branch={} screenPercentage={}",
                    hunterExists, awarenessActionActive, vampireNearby, vampireNearbyProgress, selectedBranch, screenPercentage);
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] disguise_overlay_branch selected={} reason={} screenPercentage={}",
                    "disguise".equals(selectedBranch), "disguise".equals(selectedBranch) ? "is_disguised" : "not_disguised", screenPercentage);
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_overlay_branch selected={} reason={} screenPercentage={}",
                    "awareness".equals(selectedBranch), "awareness".equals(selectedBranch) ? "nearby_vampire_and_not_disguised" : (disguised ? "suppressed_by_disguise" : "no_nearby_vampire"), screenPercentage);
        }
    }

    private void fadeInactive(@NotNull String reason) {
        selectedBranch = "none";
        screenPercentage = (int) Math.max(0F, (screenPercentage / 20F) * 10F);
        if (screenPercentage == 0) {
            screenColor = 0;
        }
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] hunter_overlay_fade reason={} percent={}", reason, screenPercentage);
        }
    }

    private void clearAll(@NotNull String reason) {
        screenPercentage = 0;
        screenColor = 0;
        selectedBranch = "none";
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] hunter_overlay_clear reason={}", reason);
            if ("world_unload".equals(reason)) {
                LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_overlay_clear reason=world_unload");
            }
        }
    }

    private boolean isAwarenessActionActive(@NotNull HunterPlayer hunter) {
        return HunterActions.AWARENESS_HUNTER != null && hunter.getActionHandler() != null && hunter.getActionHandler().isActionActive(HunterActions.AWARENESS_HUNTER);
    }

    private void render(@NotNull GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        frame++;
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] hunter_overlay_callback frame={} world={} player={}", frame, minecraft.level != null, minecraft.player != null);
        }

        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui || !minecraft.player.isAlive()) {
            return;
        }
        if (!VampirismConfig.CLIENT.renderScreenOverlay.get() && FORCE_MODE == ForceMode.NONE) {
            return;
        }

        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();

        if (FORCE_MODE == ForceMode.DISGUISE || FORCE_MODE == ForceMode.BOTH) {
            renderForced(graphics, width, height, "disguise", 100, DISGUISE_COLOR);
        }
        if (FORCE_MODE == ForceMode.AWARENESS || FORCE_MODE == ForceMode.BOTH) {
            if (ABILITY_DEBUG) {
                LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_forced_bypass mode={} actionGateIgnored=true", FORCE_MODE.id);
            }
            renderForced(graphics, width, height, "awareness", 70, AWARENESS_COLOR);
        }
        if (FORCE_MODE != ForceMode.NONE) {
            return;
        }

        if (screenPercentage <= 0) {
            return;
        }

        renderBorder(graphics, width, height, screenPercentage, screenColor);
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] hunter_overlay_render_complete branch={} percent={}", selectedBranch, screenPercentage);
            if ("disguise".equals(selectedBranch)) {
                LOGGER.info("[VAMPIRISM ABILITY DEBUG] disguise_render_geometry screen={}x{} bw={} bh={} percent={} color={}",
                        width, height, borderWidth(width, screenPercentage), borderHeight(height, screenPercentage), screenPercentage, colorHex(screenColor));
            } else if ("awareness".equals(selectedBranch)) {
                LOGGER.info("[VAMPIRISM ABILITY DEBUG] awareness_render_geometry screen={}x{} bw={} bh={} percent={} color={}",
                        width, height, borderWidth(width, screenPercentage), borderHeight(height, screenPercentage), screenPercentage, colorHex(screenColor));
            }
        }
    }

    private void renderForced(@NotNull GuiGraphics graphics, int width, int height, @NotNull String mode, int percent, int color) {
        renderBorder(graphics, width, height, percent, color);
        if (ABILITY_DEBUG) {
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] hunter_overlay_force_render mode={} screen={}x{} percent={} color={}",
                    mode, width, height, percent, colorHex(color));
            LOGGER.info("[VAMPIRISM ABILITY DEBUG] hunter_overlay_render_complete branch=force_{} percent={}", mode, percent);
        }
    }

    private void renderBorder(@NotNull GuiGraphics graphics, int width, int height, int percentage, int color) {
        int bh = borderHeight(height, percentage);
        int bw = borderWidth(width, percentage);
        int transparent = color & 0x00ffffff;

        if (bh > 0) {
            graphics.fillGradient(0, 0, width, bh, color, transparent);
            graphics.fillGradient(0, height - bh, width, height, transparent, color);
        }
        if (bw > 0) {
            renderSideBorder(graphics, 0, bw, height, color, true);
            renderSideBorder(graphics, width - bw, width, height, color, false);
        }
    }

    private void renderSideBorder(@NotNull GuiGraphics graphics, int startX, int endX, int height, int color, boolean left) {
        int width = endX - startX;
        int steps = Math.min(16, Math.max(1, width));
        int stepWidth = Math.max(1, width / steps);
        int baseAlpha = color >>> 24;
        for (int step = 0; step < steps; step++) {
            float fade = left ? 1.0F - (step / (float) steps) : (step + 1) / (float) steps;
            int alpha = Math.round(baseAlpha * fade);
            int fadedColor = (color & 0x00ffffff) | (alpha << 24);
            int x1 = left ? startX + step * stepWidth : Math.max(startX, endX - (steps - step) * stepWidth);
            int x2 = step == steps - 1 ? endX : Math.min(endX, x1 + stepWidth);
            if (x2 > x1) {
                graphics.fill(x1, 0, x2, height, fadedColor);
            }
        }
    }

    private static int borderHeight(int height, int percentage) {
        return Math.round(height / 4.0F * percentage / 100.0F);
    }

    private static int borderWidth(int width, int percentage) {
        return Math.round(width / 8.0F * percentage / 100.0F);
    }

    private static String colorHex(int color) {
        return String.format("0x%08x", color);
    }

    private enum ForceMode {
        NONE("none"),
        DISGUISE("disguise"),
        AWARENESS("awareness"),
        BOTH("both");

        private final String id;

        ForceMode(@NotNull String id) {
            this.id = id;
        }

        private static @NotNull ForceMode fromProperty(@NotNull String property) {
            return switch (property.toLowerCase()) {
                case "disguise" -> DISGUISE;
                case "awareness" -> AWARENESS;
                case "both" -> BOTH;
                default -> NONE;
            };
        }
    }
}
