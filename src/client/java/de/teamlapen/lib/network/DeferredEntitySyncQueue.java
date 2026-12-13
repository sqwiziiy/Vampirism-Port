package de.teamlapen.lib.network;

import java.util.Iterator;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Small bounded queue for entity sync packets that arrive before vanilla entity insertion. */
final class DeferredEntitySyncQueue<TScope, TUpdate> {
    private final int capacity;
    private final LinkedHashMap<Integer, Pending<TScope, TUpdate>> updates = new LinkedHashMap<>();
    private int pendingUpdateCount;

    DeferredEntitySyncQueue(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
    }

    void defer(int entityId, TScope scope, TUpdate update) {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(update, "update");
        Pending<TScope, TUpdate> pending = updates.get(entityId);
        if (pending != null && pending.scope == scope) {
            pending.values.add(update);
        } else {
            if (pending != null) remove(entityId, pending);
            pending = new Pending<>(scope);
            pending.values.add(update);
            updates.put(entityId, pending);
        }
        pendingUpdateCount++;
        while (pendingUpdateCount > capacity) {
            Iterator<Map.Entry<Integer, Pending<TScope, TUpdate>>> iterator = updates.entrySet().iterator();
            Pending<TScope, TUpdate> evicted = iterator.next().getValue();
            iterator.remove();
            pendingUpdateCount -= evicted.values.size();
        }
    }

    List<TUpdate> takeAll(int entityId, TScope scope) {
        Pending<TScope, TUpdate> pending = updates.remove(entityId);
        if (pending == null) return List.of();
        pendingUpdateCount -= pending.values.size();
        return pending.scope == scope ? List.copyOf(pending.values) : List.of();
    }

    void discardOtherScopes(TScope scope) {
        Iterator<Pending<TScope, TUpdate>> iterator = updates.values().iterator();
        while (iterator.hasNext()) {
            Pending<TScope, TUpdate> pending = iterator.next();
            if (pending.scope != scope) {
                pendingUpdateCount -= pending.values.size();
                iterator.remove();
            }
        }
    }

    void clear() {
        updates.clear();
        pendingUpdateCount = 0;
    }

    int size() {
        return pendingUpdateCount;
    }

    private void remove(int entityId, Pending<TScope, TUpdate> pending) {
        updates.remove(entityId);
        pendingUpdateCount -= pending.values.size();
    }

    private static final class Pending<TScope, TUpdate> {
        private final TScope scope;
        private final List<TUpdate> values = new ArrayList<>();

        private Pending(TScope scope) {
            this.scope = scope;
        }
    }
}
