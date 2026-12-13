package de.teamlapen.vampirism.entity.minion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinionDebugPolicyTest {
    @Test
    void ordinaryDiagnosticsAreOptInAndVerboseModeIncludesThem() {
        assertFalse(MinionDebugPolicy.debugEnabled(false, false));
        assertTrue(MinionDebugPolicy.debugEnabled(true, false));
        assertTrue(MinionDebugPolicy.debugEnabled(false, true));
    }

    @Test
    void highVolumeDiagnosticsRequireTheExplicitVerboseFlag() {
        assertFalse(MinionDebugPolicy.verboseEnabled(false));
        assertTrue(MinionDebugPolicy.verboseEnabled(true));
    }

    @Test
    void runtimePropertiesSelectOrdinaryAndVerboseModes() {
        String oldDebug = System.getProperty(MinionDebugPolicy.DEBUG_PROPERTY);
        String oldVerbose = System.getProperty(MinionDebugPolicy.VERBOSE_PROPERTY);
        try {
            System.clearProperty(MinionDebugPolicy.DEBUG_PROPERTY);
            System.clearProperty(MinionDebugPolicy.VERBOSE_PROPERTY);
            assertFalse(MinionDebugPolicy.debugEnabled());
            assertFalse(MinionDebugPolicy.verboseEnabled());

            System.setProperty(MinionDebugPolicy.DEBUG_PROPERTY, "true");
            assertTrue(MinionDebugPolicy.debugEnabled());
            assertFalse(MinionDebugPolicy.verboseEnabled());

            System.clearProperty(MinionDebugPolicy.DEBUG_PROPERTY);
            System.setProperty(MinionDebugPolicy.VERBOSE_PROPERTY, "true");
            assertTrue(MinionDebugPolicy.debugEnabled());
            assertTrue(MinionDebugPolicy.verboseEnabled());
        } finally {
            restoreProperty(MinionDebugPolicy.DEBUG_PROPERTY, oldDebug);
            restoreProperty(MinionDebugPolicy.VERBOSE_PROPERTY, oldVerbose);
        }
    }

    private static void restoreProperty(String key, String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }
}
