package de.teamlapen.vampirism.entity;

/** Tracks the simple hit-total and DPS interval used by test training dummies. */
public final class TrainingDummyDamageTracker {
    private int startTick;
    private float damageTaken;

    public boolean isRecording() {
        return startTick != 0;
    }

    public void start(int tick) {
        startTick = tick;
    }

    public void record(float amount) {
        if (isRecording()) {
            damageTaken += amount;
        }
    }

    public float damageTaken() {
        return damageTaken;
    }

    public float damagePerSecond(int currentTick) {
        return damageTaken / (float) (currentTick - startTick) * 20.0F;
    }
}
