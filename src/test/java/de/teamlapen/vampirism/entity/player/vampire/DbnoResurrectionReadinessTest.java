package de.teamlapen.vampirism.entity.player.vampire;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DbnoResurrectionReadinessTest {
    @Test
    void localPredictionAloneCannotEnableResurrection() {
        DbnoResurrectionReadiness state = new DbnoResurrectionReadiness();
        assertFalse(state.isReady());
        assertFalse(state.tryMarkRequestPending());
    }

    @Test
    void authoritativeZeroAllowsOnlyOnePendingRequest() {
        DbnoResurrectionReadiness state = new DbnoResurrectionReadiness();
        assertTrue(state.applyOwnerSnapshot(4, true, 0, true));
        assertTrue(state.isReady());
        assertTrue(state.canRequest());
        assertTrue(state.tryMarkRequestPending());
        assertFalse(state.tryMarkRequestPending());
        assertTrue(state.isReady());
        assertFalse(state.canRequest());
    }

    @Test
    void repeatedReadySnapshotsKeepPendingRequestDisabledUntilAuthoritativeResponse() {
        DbnoResurrectionReadiness state = new DbnoResurrectionReadiness();
        state.applyOwnerSnapshot(4, true, 0, true);
        assertTrue(state.tryMarkRequestPending());

        assertTrue(state.applyOwnerSnapshot(5, true, 0, true));
        assertTrue(state.isReady());
        assertFalse(state.canRequest());
        assertFalse(state.tryMarkRequestPending());

        assertTrue(state.applyOwnerSnapshot(6, true, 0, true));
        assertFalse(state.canRequest());
        assertFalse(state.tryMarkRequestPending());
    }

    @Test
    void staleOrUnrelatedReadySnapshotCannotReleasePendingRequest() {
        DbnoResurrectionReadiness state = new DbnoResurrectionReadiness();
        state.applyOwnerSnapshot(8, true, 0, true);
        assertTrue(state.tryMarkRequestPending());

        assertFalse(state.applyOwnerSnapshot(8, true, 0, true));
        assertFalse(state.applyOwnerSnapshot(7, true, 1, true));
        assertFalse(state.tryMarkRequestPending());
    }

    @Test
    void rejectionAtPositiveTimerReleasesLatchAndLaterZeroEnablesRetry() {
        DbnoResurrectionReadiness state = new DbnoResurrectionReadiness();
        state.applyOwnerSnapshot(10, true, 0, true);
        assertTrue(state.tryMarkRequestPending());

        assertTrue(state.applyOwnerSnapshot(11, true, 17, true));
        assertFalse(state.isReady());
        assertFalse(state.canRequest());
        assertFalse(state.tryMarkRequestPending());
        assertTrue(state.applyOwnerSnapshot(12, true, 0, true));
        assertTrue(state.isReady());
        assertTrue(state.canRequest());
        assertTrue(state.tryMarkRequestPending());
    }

    @Test
    void completionDeathAndNewEpisodeDoNotReviveAStaleScreenState() {
        DbnoResurrectionReadiness state = new DbnoResurrectionReadiness();
        state.applyOwnerSnapshot(20, true, 0, true);
        assertTrue(state.tryMarkRequestPending());

        assertTrue(state.applyOwnerSnapshot(21, false, -1, true));
        assertFalse(state.isReady());
        assertFalse(state.applyOwnerSnapshot(20, true, 0, true));
        assertFalse(state.isReady());

        state.applyOwnerSnapshot(22, true, 1200, true);
        assertFalse(state.isReady());
        assertTrue(state.applyOwnerSnapshot(23, true, 0, true));
        assertTrue(state.isReady());

        state.clearForDeath();
        assertFalse(state.isReady());
        assertFalse(state.canRequest());
        assertFalse(state.applyOwnerSnapshot(23, true, 0, true));
        assertFalse(state.isReady());
    }

    @Test
    void deadOrCompletedOwnerSnapshotsAreNeverReady() {
        DbnoResurrectionReadiness state = new DbnoResurrectionReadiness();
        state.applyOwnerSnapshot(1, true, 0, false);
        assertFalse(state.isReady());
        state.applyOwnerSnapshot(2, false, -1, true);
        assertFalse(state.isReady());
    }
}
