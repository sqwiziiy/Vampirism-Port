package de.teamlapen.vampirism.api.event;

/**
 * Base class for Vampirism events, replacing Forge's net.minecraftforge.eventbus.api.Event.
 * Cancellation is supported by subclasses; fire via static Event<T> fields.
 */
public abstract class VampirismEvent {
    private boolean cancelled = false;

    public boolean isCanceled() {
        return cancelled;
    }

    public void setCanceled(boolean cancelled) {
        this.cancelled = cancelled;
    }
}
