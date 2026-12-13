package de.teamlapen.vampirism.client;

import org.jetbrains.annotations.Nullable;

/**
 * Holds the client-side Garlic Diffuser GUI bridge implementation.
 * Common code can query this without referencing Minecraft client classes.
 */
public final class GarlicDiffuserClientBridgeManager {
    private static @Nullable IGarlicDiffuserClientBridge instance;

    public static void setInstance(@Nullable IGarlicDiffuserClientBridge bridge) {
        instance = bridge;
    }

    public static @Nullable IGarlicDiffuserClientBridge getInstance() {
        return instance;
    }

    private GarlicDiffuserClientBridgeManager() {
    }
}
