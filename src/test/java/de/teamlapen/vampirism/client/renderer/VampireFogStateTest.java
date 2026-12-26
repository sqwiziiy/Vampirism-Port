package de.teamlapen.vampirism.client.renderer;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VampireFogStateTest {
    @Test void everyActiveTickMatchesRc7RangeAcrossRenderDistancesAndVista() {
        var f = new VampireFogState();
        assertTrue(f.scope(new Object(), new Object()));
        f.setSources(false, true);
        for (int tick = 1; tick <= 60; tick++) {
            f.tick();
            for (float distance : new float[]{32F, 128F, 512F})
                for (float multiplier : new float[]{1F, 2F, 3.25F}) {
                    float old = 60F / tick / 1.5F * multiplier;
                    assertEquals(Math.min(distance * .75F, 6F * old), VampireFogState.near(distance, f.fade(multiplier)));
                    assertEquals(Math.min(distance, 50F * old), VampireFogState.far(distance, f.fade(multiplier)));
                }
        }
        f.tick();
        assertEquals(60, f.ticks());
    }

    @Test void overlapDoesNotStackOrRestartAndExitFadesToZero() {
        var f = new VampireFogState();
        f.scope(new Object(), new Object());
        f.setSources(false, true); f.tick();
        f.setSources(true, true); f.tick();
        f.setSources(true, false); f.tick();
        assertEquals(3, f.ticks());
        f.setSources(false, false); f.tick();
        assertEquals(2, f.ticks());
        f.tick(); f.tick(); f.tick();
        assertEquals(0, f.ticks());
    }

    @Test void unloadDeathAndReplacementsClearIdentityBeforeNextDraw() {
        Object world = new Object(), player = new Object(), other = new Object();
        var f = new VampireFogState();
        assertTrue(f.scope(world, player));
        f.setSources(true, false); f.tick();
        assertFalse(f.scope(world, player)); assertEquals(1, f.ticks());
        assertFalse(f.owns(other, player)); assertFalse(f.owns(world, other));
        assertTrue(f.scope(other, player)); assertEquals(0, f.ticks()); assertFalse(f.inside());
        f.setSources(true, false); f.tick();
        assertTrue(f.scope(other, null)); assertFalse(f.hasScope()); assertEquals(0, f.ticks());
        assertTrue(f.scope(other, other)); assertEquals(0, f.ticks());
        assertTrue(f.scope(null, null)); assertFalse(f.owns(null, null));
    }

    @Test void nonAirAndStatusEffectFogAlwaysRetainPriority() {
        assertTrue(VampireFogState.airAllowed(true, false));
        assertFalse(VampireFogState.airAllowed(false, false));
        assertFalse(VampireFogState.airAllowed(true, true));
        assertFalse(VampireFogState.airAllowed(false, true));
    }
}
