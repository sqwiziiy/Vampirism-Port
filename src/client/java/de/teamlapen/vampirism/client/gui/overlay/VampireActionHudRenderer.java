package de.teamlapen.vampirism.client.gui.overlay;

import de.teamlapen.vampirism.client.gui.hud.HudArt;
import de.teamlapen.vampirism.client.gui.hud.HudConfig;
import de.teamlapen.vampirism.client.gui.hud.HudElement;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.api.entity.player.actions.IActionHandler;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.util.RegUtil;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

@Environment(EnvType.CLIENT)
public final class VampireActionHudRenderer {
    private static final int SPACING = 20;

    private VampireActionHudRenderer() {}

    public static void register() {
        HudConfig.initialize();
        HudRenderCallback.EVENT.register((graphics, tickDelta) -> render(graphics));
    }

    private static void render(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.player == null) {
            return;
        }
        FactionPlayerHandler.getCurrentFactionPlayer(minecraft.player).ifPresent(factionPlayer -> {
            IActionHandler<?> actionHandler = factionPlayer.getActionHandler();
            List<IAction<?>> actions = collectHudActions(actionHandler);
            if (actions.isEmpty()) {
                return;
            }

            int width = minecraft.getWindow().getGuiScaledWidth();
            int height = minecraft.getWindow().getGuiScaledHeight();
            IAction<?> selected = actionHandler.getSelectedAction();
            var draw = HudArt.begin(graphics, HudElement.ACTIONS, HudConfig.edit().layout(), width, height,
                    HudArt.actionBounds(width, height, actions.size(), selected != null));
            if (draw == HudArt.Draw.SKIP) return;
            try {
                int x = width - 24;
                for (IAction<?> action : actions) {
                    ResourceLocation id = RegUtil.id(action);
                    ResourceLocation texture = new ResourceLocation(id.getNamespace(), "textures/actions/" + id.getPath() + ".png");
                    HudArt.actionIcon(graphics, texture, x, height - 58,
                            getPercentage(actionHandler, action), action.equals(selected));
                    x -= SPACING;
                }
            } finally { draw.end(graphics); }
        });
    }

    private static List<IAction<?>> collectHudActions(IActionHandler<?> actionHandler) {
        List<IAction<?>> actions = new ArrayList<>();
        IAction<?> selected = actionHandler.getSelectedAction();
        if (selected != null) {
            actions.add(selected);
        }
        for (IAction<?> action : actionHandler.getUnlockedActions()) {
            if (action.equals(selected)) {
                continue;
            }
            if (getPercentage(actionHandler, action) != 0F) {
                actions.add(action);
            }
        }
        return actions;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static float getPercentage(IActionHandler<?> actionHandler, IAction<?> action) {
        return ((IActionHandler) actionHandler).getPercentageForAction((IAction) action);
    }
}
