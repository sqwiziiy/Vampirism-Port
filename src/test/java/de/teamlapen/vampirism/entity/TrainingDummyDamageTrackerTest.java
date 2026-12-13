package de.teamlapen.vampirism.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrainingDummyDamageTrackerTest {
    @Test
    void recordsDamageOnlyAfterRecordingStarts() {
        TrainingDummyDamageTracker tracker = new TrainingDummyDamageTracker();
        tracker.record(4.0F);
        assertEquals(0.0F, tracker.damageTaken());

        tracker.start(10);
        tracker.record(4.0F);
        assertEquals(4.0F, tracker.damageTaken());
    }

    @Test
    void calculatesDamagePerSecondUsingTwentyTicksPerSecond() {
        TrainingDummyDamageTracker tracker = new TrainingDummyDamageTracker();
        tracker.start(10);
        tracker.record(8.0F);

        assertEquals(16.0F, tracker.damagePerSecond(20));
    }

    @Test
    void retainsForgeZeroTickSentinelBehavior() {
        TrainingDummyDamageTracker tracker = new TrainingDummyDamageTracker();
        tracker.start(0);

        assertFalse(tracker.isRecording());
        tracker.record(8.0F);
        assertEquals(0.0F, tracker.damageTaken());

        tracker.start(1);
        assertTrue(tracker.isRecording());
    }
}
