package de.teamlapen.vampirism.client.compat.modmenu;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import de.teamlapen.vampirism.client.gui.config.VampirismConfigHub;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Only discovered by Mod Menu; neither our client initializer nor common code loads this class. */
@Environment(EnvType.CLIENT)
public final class VampirismModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return VampirismConfigHub::new;
    }
}
