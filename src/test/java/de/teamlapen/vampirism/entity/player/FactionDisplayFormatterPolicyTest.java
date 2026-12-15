package de.teamlapen.vampirism.entity.player;

import de.teamlapen.vampirism.config.VampirismConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FactionDisplayFormatterPolicyTest {
    @Test
    void explicitModesAreIndependentFromLegacyAndDisguiseState() {
        var modes = VampirismConfig.Server.FactionDisplayMode.values();
        for (var mode : modes) {
            for (boolean legacy : new boolean[]{false, true}) {
                for (boolean disguised : new boolean[]{false, true}) {
                    boolean expected = switch (mode) {
                        case LEGACY -> legacy;
                        case ALWAYS -> true;
                        case NEVER -> false;
                        case HIDE_WHEN_DISGUISED -> !disguised;
                    };
                    assertEquals(expected, FactionDisplayFormatter.modeEnabled(mode, legacy, disguised),
                            () -> "mode=" + mode + " legacy=" + legacy + " disguised=" + disguised);
                }
            }
        }
    }

    @Test
    void defaultDisplayModesPreserveExistingChatAndLeaveTabUntouched() {
        assertEquals(VampirismConfig.Server.FactionDisplayMode.LEGACY,
                VampirismConfig.SERVER.chatFactionColorMode.get());
        assertEquals(VampirismConfig.Server.FactionDisplayMode.LEGACY,
                VampirismConfig.SERVER.chatLordPrefixMode.get());
        assertEquals(VampirismConfig.Server.FactionDisplayMode.NEVER,
                VampirismConfig.SERVER.chatFactionPrefixMode.get());
        assertEquals(VampirismConfig.Server.FactionDisplayMode.NEVER,
                VampirismConfig.SERVER.tabFactionColorMode.get());
        assertEquals(VampirismConfig.Server.FactionDisplayMode.NEVER,
                VampirismConfig.SERVER.tabFactionPrefixMode.get());
        assertEquals(VampirismConfig.Server.FactionDisplayMode.NEVER,
                VampirismConfig.SERVER.tabLordPrefixMode.get());
    }
}
