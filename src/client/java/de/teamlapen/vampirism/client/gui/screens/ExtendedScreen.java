package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.inventory.TaskMenu;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Interface for screens that need access to TaskMenu
 * Phase 20C: Ported to Fabric
 */
@Environment(EnvType.CLIENT)
public interface ExtendedScreen {

    /**
     * @return {@link de.teamlapen.vampirism.inventory.TaskMenu} of the screen
     */
    TaskMenu getTaskContainer();
}
