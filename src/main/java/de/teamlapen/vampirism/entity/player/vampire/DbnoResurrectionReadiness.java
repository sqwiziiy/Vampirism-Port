package de.teamlapen.vampirism.entity.player.vampire;

/** Tracks the owner's authoritative DBNO snapshot and one outstanding revive request. */
final class DbnoResurrectionReadiness {
    private long lastOwnerSequence = -1;
    private boolean ownerSnapshotReceived;
    private boolean downed;
    private boolean alive;
    private int timer = -1;
    private boolean requestPending;

    boolean applyOwnerSnapshot(long sequence, boolean isDowned, int remainingTicks, boolean isAlive) {
        if (sequence <= lastOwnerSequence) {
            return false;
        }
        lastOwnerSequence = sequence;
        ownerSnapshotReceived = true;
        downed = isDowned;
        timer = remainingTicks;
        alive = isAlive;
        if (!isReady()) {
            requestPending = false;
        }
        return true;
    }

    long nextLegacySequence() {
        return lastOwnerSequence + 1;
    }

    boolean isReady() {
        return ownerSnapshotReceived && downed && alive && timer == 0;
    }

    boolean canRequest() {
        return isReady() && !requestPending;
    }

    boolean tryMarkRequestPending() {
        if (!canRequest()) {
            return false;
        }
        requestPending = true;
        return true;
    }

    void clearForDeath() {
        ownerSnapshotReceived = false;
        downed = false;
        alive = false;
        timer = -1;
        requestPending = false;
    }

}
