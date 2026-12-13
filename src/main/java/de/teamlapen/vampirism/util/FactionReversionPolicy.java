package de.teamlapen.vampirism.util;

/** Shared server policy for the two faction reversion rituals. */
public final class FactionReversionPolicy {
    private FactionReversionPolicy() { }

    public static boolean shouldDie(boolean hardcore, boolean allowFactionResetWithoutDeath) {
        return !hardcore && !allowFactionResetWithoutDeath;
    }
}
