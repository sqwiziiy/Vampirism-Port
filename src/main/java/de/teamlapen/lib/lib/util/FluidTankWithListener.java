package de.teamlapen.lib.lib.util;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Fluid tank with a listener for content change notifications.
 * NOTE: Full implementation requires Fabric Transfer API (Phase 9).
 * Retained as a stub so call sites compile.
 */
public class FluidTankWithListener {

    private final int capacity;
    private boolean drainable = true;
    @Nullable
    private IFluidTankListener listener;

    public FluidTankWithListener(int capacity) {
        this.capacity = capacity;
    }

    public FluidTankWithListener(int capacity, @SuppressWarnings("unused") Predicate<?> validator) {
        this.capacity = capacity;
    }

    public void setDrainable(boolean drainable) {
        this.drainable = drainable;
    }

    public @NotNull FluidTankWithListener setListener(IFluidTankListener listener) {
        this.listener = listener;
        return this;
    }

    protected void onContentsChanged() {
        if (this.listener != null) {
            this.listener.onTankContentChanged();
        }
    }

    public int getCapacity() {
        return capacity;
    }

    public interface IFluidTankListener {
        void onTankContentChanged();
    }
}
