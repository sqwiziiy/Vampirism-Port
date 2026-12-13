package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.inventory.RevertBackMenu;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

/** Confirmation UI for the server-opened, server-authorized faction reversion menu. */
@Environment(EnvType.CLIENT)
public class RevertBackScreen extends ConfirmScreen implements MenuAccess<RevertBackMenu> {
    private final RevertBackMenu menu;

    public RevertBackScreen(RevertBackMenu menu, Inventory playerInventory, Component title) {
        super(confirmed -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (confirmed && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, RevertBackMenu.CONFIRM_BUTTON);
            } else if (minecraft.player != null) {
                minecraft.player.closeContainer();
            }
            minecraft.setScreen(null);
        }, Component.translatable("gui.vampirism.revertback.head"), Component.translatable(
                menu.shouldDie() ? "gui.vampirism.revertback.desc" : "gui.vampirism.revertback.desc.safe"));
        this.menu = menu;
    }

    @Override
    public @NotNull RevertBackMenu getMenu() {
        return menu;
    }
}
