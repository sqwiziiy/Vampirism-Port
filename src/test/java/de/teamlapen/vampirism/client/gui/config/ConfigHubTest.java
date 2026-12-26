package de.teamlapen.vampirism.client.gui.config;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class ConfigHubTest {
    @Test void allRowsRemainReachableWithoutClippedBottomControls() {
        for (int w : new int[]{160, 240, 320, 800}) for (int h : new int[]{90, 120, 180, 240, 450})
            for (int total : new int[]{6, 11}) {
                int next = 0;
                var first = ConfigListScreen.Layout.calculate(w, h, 0, total);
                for (int page = 0; page < first.pages(); page++) {
                    var layout = ConfigListScreen.Layout.calculate(w, h, page, total);
                    assertEquals(next, layout.first());
                    assertTrue(layout.end() > layout.first());
                    assertTrue(layout.left() >= 0);
                    assertTrue(layout.left() + layout.width() <= w);
                    assertTrue(30 + (layout.end() - layout.first() - 1) * 34 + 32 <= layout.footerY());
                    assertTrue(layout.footerY() + 20 <= h);
                    next = layout.end();
                }
                assertEquals(total, next);
                assertEquals(first.pages()-1, ConfigListScreen.Layout.calculate(w, h, 100, total).page());
            }
    }

    @Test void clothAndScopeMustBothBeAvailableForSettings() {
        for (boolean cloth : new boolean[]{true,false})
            for (boolean failure : new boolean[]{true,false})
                for (boolean scope : new boolean[]{true,false}) {
                    assertEquals(cloth && !failure && scope,
                            VampirismConfigHub.settingAllowed(cloth, failure, scope));
                }
    }

    @Test void statusInventoryHasStableUniqueIdsAndDoesNotClaimArbitraryCompatibility() {
        var mods = ConfigCompatibilityScreen.MODS;
        assertEquals(11, Arrays.stream(mods).map(ConfigCompatibilityScreen.Integration::id).distinct().count());
        for (var mod : mods) {
            assertEquals("compat.absent", ConfigCompatibilityScreen.statusKey(mod, null));
            if (!mod.id().equals("iris"))
                assertEquals("compat.detected", ConfigCompatibilityScreen.statusKey(mod, "any"));
            else {
                assertEquals("compat.iris_limited", ConfigCompatibilityScreen.statusKey(mod, "1.7.6+mc1.20.1"));
                assertEquals("compat.iris_untested", ConfigCompatibilityScreen.statusKey(mod, "1.7.7+mc1.20.1"));
            }
        }
    }
}
