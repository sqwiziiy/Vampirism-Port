package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import static de.teamlapen.vampirism.blockentity.VillageRaidFeedbackPolicy.Side.*;
import static org.junit.jupiter.api.Assertions.*;

class VillageRaidFeedbackPolicyTest {
    @Test
    void rolesFollowActualMatchRatherThanFactionName() {
        assertEquals(ATTACKER, VillageRaidFeedbackPolicy.side(true, false));
        assertEquals(DEFENDER, VillageRaidFeedbackPolicy.side(false, true));
        assertEquals(NEUTRAL, VillageRaidFeedbackPolicy.side(false, false));
    }

    @Test
    void bellHighlightsOpposingRaidSideOnly() {
        assertTrue(VillageRaidFeedbackPolicy.shouldGlow(ATTACKER, DEFENDER));
        assertTrue(VillageRaidFeedbackPolicy.shouldGlow(DEFENDER, ATTACKER));
        assertFalse(VillageRaidFeedbackPolicy.shouldGlow(ATTACKER, ATTACKER));
        assertFalse(VillageRaidFeedbackPolicy.shouldGlow(DEFENDER, DEFENDER));
        assertFalse(VillageRaidFeedbackPolicy.shouldGlow(ATTACKER, NEUTRAL));
        assertFalse(VillageRaidFeedbackPolicy.shouldGlow(DEFENDER, NEUTRAL));
    }

    @Test
    void neutralBellRingerHighlightsBothRaidSidesButNoBystanders() {
        assertTrue(VillageRaidFeedbackPolicy.shouldGlow(NEUTRAL, ATTACKER));
        assertTrue(VillageRaidFeedbackPolicy.shouldGlow(NEUTRAL, DEFENDER));
        assertFalse(VillageRaidFeedbackPolicy.shouldGlow(NEUTRAL, NEUTRAL));
    }

    @Test
    void finalPhaseShowsOpposingCountToEachSideAndGenericTextToBystanders() {
        var attacker = VillageRaidFeedbackPolicy.finalPhaseNotice(ATTACKER, 3, 7);
        var defender = VillageRaidFeedbackPolicy.finalPhaseNotice(DEFENDER, 3, 7);
        var neutral = VillageRaidFeedbackPolicy.finalPhaseNotice(NEUTRAL, 3, 7);
        assertEquals("text.vampirism.village.almost_captured", attacker.translationKey());
        assertEquals(Integer.valueOf(7), attacker.remaining());
        assertEquals("text.vampirism.village.defense_remaining", defender.translationKey());
        assertEquals(Integer.valueOf(3), defender.remaining());
        assertEquals("text.vampirism.village.final_phase", neutral.translationKey());
        assertNull(neutral.remaining());
    }

    @Test
    void zeroOpponentsIsAValidCountNotAFalseNeutralRole() {
        assertEquals(Integer.valueOf(0), VillageRaidFeedbackPolicy.finalPhaseNotice(ATTACKER, 4, 0).remaining());
        assertEquals(Integer.valueOf(0), VillageRaidFeedbackPolicy.finalPhaseNotice(DEFENDER, 0, 4).remaining());
    }
}
