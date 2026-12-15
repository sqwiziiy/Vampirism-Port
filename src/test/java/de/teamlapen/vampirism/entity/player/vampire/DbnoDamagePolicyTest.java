package de.teamlapen.vampirism.entity.player.vampire;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DbnoDamagePolicyTest {
    private static final List<String> DOWNABLE_SOURCES = List.of("player", "mob", "arrow", "vampire_on_fire");

    @Test
    void bypassingInvulnerabilityIsAlwaysLethal() {
        assertTrue(DbnoDamagePolicy.canKillVampires(true, "player", DOWNABLE_SOURCES, false, false));
    }

    @Test
    void unlistedSourceIsLethal() {
        assertTrue(DbnoDamagePolicy.canKillVampires(false, "generic", DOWNABLE_SOURCES, false, false));
    }

    @Test
    void listedOrdinarySourcesEnterDbno() {
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "player", DOWNABLE_SOURCES, false, false));
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "arrow", DOWNABLE_SOURCES, false, false));
    }

    @Test
    void canonicalVanillaMessageIdsAreDownable() {
        List<String> canonical = List.of("fallingBlock", "dragonBreath", "fireball");
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "fallingBlock", canonical, false, false));
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "dragonBreath", canonical, false, false));
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "fireball", canonical, false, false));
    }

    @Test
    void legacyConfiguredSpellingsRemainDownableWithoutMigration() {
        List<String> legacy = List.of("falling_block", "dragon_breath", "fireBall");
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "fallingBlock", legacy, false, false));
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "dragonBreath", legacy, false, false));
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "fireball", legacy, false, false));
    }

    @Test
    void customExclusionsAndUnrelatedIdsRemainExact() {
        List<String> exclusions = List.of("player", "modded:falling_block", "Fireball");
        assertTrue(DbnoDamagePolicy.canKillVampires(false, "fallingBlock", exclusions, false, false));
        assertTrue(DbnoDamagePolicy.canKillVampires(false, "dragonBreath", exclusions, false, false));
        assertTrue(DbnoDamagePolicy.canKillVampires(false, "fireball", exclusions, false, false));
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "modded:falling_block", exclusions, false, false));
        assertTrue(DbnoDamagePolicy.canKillVampires(false, "modded:fallingBlock", exclusions, false, false));
        assertTrue(DbnoDamagePolicy.canKillVampires(false, "fireBall", exclusions, false, false));
    }

    @Test
    void directHunterOrStakeAttackerRemainsLethal() {
        assertTrue(DbnoDamagePolicy.canKillVampires(false, "player", DOWNABLE_SOURCES, true, false));
        assertTrue(DbnoDamagePolicy.canKillVampires(false, "mob", DOWNABLE_SOURCES, true, false));
    }

    @Test
    void directVampireKillerArrowRemainsLethal() {
        assertTrue(DbnoDamagePolicy.canKillVampires(false, "arrow", DOWNABLE_SOURCES, false, true));
        assertFalse(DbnoDamagePolicy.canKillVampires(false, "arrow", DOWNABLE_SOURCES, false, false));
    }

    @Test
    void onlyEligibleVampiresEnterDbno() {
        assertTrue(DbnoDamagePolicy.shouldEnterDbno(1, false, false));
        assertFalse(DbnoDamagePolicy.shouldEnterDbno(0, false, false));
        assertFalse(DbnoDamagePolicy.shouldEnterDbno(1, true, false));
        assertFalse(DbnoDamagePolicy.shouldEnterDbno(1, false, true));
    }

    @Test
    void initialTimerUsesDurationAndNeverStartsAtZero() {
        assertEquals(1200, DbnoDamagePolicy.initialTimer(1200, 0));
        assertEquals(200, DbnoDamagePolicy.initialTimer(1200, 1000));
        assertEquals(1, DbnoDamagePolicy.initialTimer(1200, 1200));
        assertEquals(1, DbnoDamagePolicy.initialTimer(0, 0));
    }

    @Test
    void timerStopsAtZeroAndOnlyZeroAllowsResurrection() {
        assertEquals(1, DbnoDamagePolicy.tickTimer(2));
        assertEquals(0, DbnoDamagePolicy.tickTimer(1));
        assertEquals(0, DbnoDamagePolicy.tickTimer(0));
        assertEquals(-1, DbnoDamagePolicy.tickTimer(-1));
        assertFalse(DbnoDamagePolicy.canResurrect(1));
        assertTrue(DbnoDamagePolicy.canResurrect(0));
        assertFalse(DbnoDamagePolicy.canResurrect(-1));
    }
}
