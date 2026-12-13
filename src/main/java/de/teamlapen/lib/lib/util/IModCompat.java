package de.teamlapen.lib.lib.util;

import org.jetbrains.annotations.Nullable;

/**
 * Handles compatibility for a single mod.
 * @deprecated Will be removed once all integrations use their own class.
 */
@Deprecated(forRemoval = true)
public interface IModCompat extends IInitListener {

    /**
     * Can be null if all versions are accepted.
     */
    @Nullable
    default String getAcceptedVersionRange() {
        return null;
    }

    String getModID();
}
