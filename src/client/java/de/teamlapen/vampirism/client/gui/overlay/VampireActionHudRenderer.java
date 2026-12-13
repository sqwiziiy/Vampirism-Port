package de.teamlapen.vampirism.client.gui.overlay;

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
    private static final int ICON_SIZE = 16;
    private static final int SPACING = 20;

    private VampireActionHudRenderer() {}

    public static void register() {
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

            int x = minecraft.getWindow().getGuiScaledWidth() - 24;
            int y = minecraft.getWindow().getGuiScaledHeight() - 58;
            for (IAction<?> action : actions) {
                drawAction(graphics, actionHandler, action, x, y, action.equals(actionHandler.getSelectedAction()));
                x -= SPACING;
            }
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

    private static void drawAction(GuiGraphics graphics, IActionHandler<?> actionHandler, IAction<?> action, int x, int y, boolean selected) {
        ResourceLocation id = RegUtil.id(action);
        ResourceLocation texture = new ResourceLocation(id.getNamespace(), "textures/actions/" + id.getPath() + ".png");
        if (selected) {
            graphics.fill(x - 2, y - 2, x + ICON_SIZE + 2, y + ICON_SIZE + 2, 0xAA3FA1BF);
        }
        graphics.blit(texture, x, y, 0, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);

        float percentage = getPercentage(actionHandler, action);
        if (percentage < 0F) {
            int height = Math.round(ICON_SIZE * Math.min(1F, -percentage));
            graphics.fill(x, y, x + ICON_SIZE, y + height, 0xAA202020);
        } else if (percentage > 0F) {
            int height = Math.round(ICON_SIZE * Math.min(1F, percentage));
            graphics.fill(x, y + ICON_SIZE - height, x + ICON_SIZE, y + ICON_SIZE, 0x6600FF55);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static float getPercentage(IActionHandler<?> actionHandler, IAction<?> action) {
        return ((IActionHandler) actionHandler).getPercentageForAction((IAction) action);
    }
}
