package de.teamlapen.vampirism.client;

import de.teamlapen.vampirism.blockentity.GarlicDiffuserBlockEntity;
import net.minecraft.network.chat.Component;

/**
 * Client-side bridge for opening the Garlic Diffuser GUI without common-code
 * references to Minecraft client classes.
 */
public interface IGarlicDiffuserClientBridge {
    void openGui(GarlicDiffuserBlockEntity blockEntity, Component title);
}
