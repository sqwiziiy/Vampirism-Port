package de.teamlapen.vampirism.client;

import org.jetbrains.annotations.Nullable;

/**
 * Manages the Fog Diffuser screen bridge instance.
 * Initialized client-side only by VampirismModFabricClient.
 * Accessed from common code with null-check for safety.
 */
public class FogDiffuserScreenBridgeManager {
    private static @Nullable IFogDiffuserScreenBridge instance;

    public static void setInstance(@Nullable IFogDiffuserScreenBridge bridge) {
        instance = bridge;
    }

    public static @Nullable IFogDiffuserScreenBridge getInstance() {
        return instance;
    }

    private FogDiffuserScreenBridgeManager() {
    }
}
