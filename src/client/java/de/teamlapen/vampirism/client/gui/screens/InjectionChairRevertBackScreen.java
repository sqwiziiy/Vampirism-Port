package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.inventory.RevertBackMenu;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

/**
 * Screen wrapper for RevertBackMenu (used with Medical Chair / Injection Chair).
 * Extends RevertBackScreen to show the confirmation dialog while implementing MenuAccess.
 * Ported from Forge (Phase 15C).
 */
@Environment(EnvType.CLIENT)
public class InjectionChairRevertBackScreen extends RevertBackScreen implements MenuAccess<RevertBackMenu> {
    private final RevertBackMenu menu;

    public InjectionChairRevertBackScreen(RevertBackMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.menu = menu;
    }

    @Override
    public @NotNull RevertBackMenu getMenu() {
        return this.menu;
    }
}
