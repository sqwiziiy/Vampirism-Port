package de.teamlapen.vampirism.entity.minion;

/** Controls opt-in minion diagnostics without changing minion behavior. */
public final class MinionDebugPolicy {
    static final String DEBUG_PROPERTY = "vampirism.minionDebug";
    static final String VERBOSE_PROPERTY = "vampirism.minionVerboseDebug";

    private MinionDebugPolicy() {
    }

    public static boolean debugEnabled() {
        return debugEnabled(Boolean.getBoolean(DEBUG_PROPERTY), Boolean.getBoolean(VERBOSE_PROPERTY));
    }

    public static boolean verboseEnabled() {
        return Boolean.getBoolean(VERBOSE_PROPERTY);
    }

    static boolean debugEnabled(boolean ordinaryDebug, boolean verboseDebug) {
        return ordinaryDebug || verboseDebug;
    }

    static boolean verboseEnabled(boolean verboseDebug) {
        return verboseDebug;
    }
}
