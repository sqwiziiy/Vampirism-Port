package de.teamlapen.vampirism.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DbnoConfigDefaultsTest {
    @Test
    void newlyGeneratedServerConfigUsesMinecraft1201MessageIds() {
        assertTrue(VampirismConfig.DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES.contains("fallingBlock"));
        assertTrue(VampirismConfig.DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES.contains("dragonBreath"));
        assertTrue(VampirismConfig.DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES.contains("fireball"));
        assertFalse(VampirismConfig.DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES.contains("falling_block"));
        assertFalse(VampirismConfig.DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES.contains("dragon_breath"));
        assertFalse(VampirismConfig.DEFAULT_DBNO_IMMORTAL_DAMAGE_SOURCES.contains("fireBall"));
    }
}
