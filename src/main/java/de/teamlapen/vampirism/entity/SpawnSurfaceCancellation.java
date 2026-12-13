package de.teamlapen.vampirism.entity;

/** Per-entity marker used to carry a Forge-equivalent finalize-spawn cancellation to insertion. */
public interface SpawnSurfaceCancellation {
    boolean vampirism$isSpawnSurfaceCancelled();

    void vampirism$setSpawnSurfaceCancelled(boolean cancelled);
}
