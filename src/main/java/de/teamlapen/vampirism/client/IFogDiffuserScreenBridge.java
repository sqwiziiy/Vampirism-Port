package de.teamlapen.vampirism.client;

import de.teamlapen.vampirism.blockentity.FogDiffuserBlockEntity;
import net.minecraft.network.chat.Component;

/**
 * Fabric-equivalent safe bridge for opening Fog Diffuser screen.
 * This interface lives in common code but has NO direct client-only class references.
 * The actual implementation (which opens Minecraft screen) is registered client-side only.
 */
public interface IFogDiffuserScreenBridge {
    /**
     * Open Fog Diffuser screen on the logical client.
     * Safe to call from anywhere when {@code level.isClientSide} is true.
     *
     * @param blockEntity the Fog Diffuser block entity
     * @param title the screen title
     */
    void openScreen(FogDiffuserBlockEntity blockEntity, Component title);
}
