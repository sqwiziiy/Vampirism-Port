package de.teamlapen.vampirism.blockentity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Index of raids with active HUD subscriptions, confined to the server thread.
 * Viewer membership itself belongs exclusively to the network boss event.
 * Never looks up blocks or loads a chunk to invalidate a subscription.
 */
final class RaidBarAudience<W, R, P> {
    private final Map<W, Set<R>> worlds = new IdentityHashMap<>();
    private final Function<R, Collection<P>> members;
    private final BiConsumer<R, P> add;
    private final BiConsumer<R, P> remove;

    RaidBarAudience(Function<R, Collection<P>> members, BiConsumer<R, P> add, BiConsumer<R, P> remove) {
        this.members = members;
        this.add = add;
        this.remove = remove;
    }

    private static <T> Set<T> identities() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }

    void update(W world, R raid, Collection<P> visible) {
        Set<P> additions = identities();
        additions.addAll(visible);
        // Remove old player instances before adding a replacement. Respawn may
        // reuse the network entity ID (and the same client connection).
        for (P previous : new ArrayList<>(members.apply(raid))) {
            if (!additions.remove(previous)) remove.accept(raid, previous);
        }
        additions.forEach(p -> add.accept(raid, p));
        if (members.apply(raid).isEmpty()) forget(world, raid);
        else worlds.computeIfAbsent(world, ignored -> identities()).add(raid);
    }

    void removeIf(W world, BiPredicate<R, P> invalid) {
        Set<R> raids = worlds.get(world);
        if (raids == null) return;
        for (Iterator<R> it = raids.iterator(); it.hasNext();) {
            R raid = it.next();
            for (P p : new ArrayList<>(members.apply(raid))) {
                if (invalid.test(raid, p)) remove.accept(raid, p);
            }
            if (members.apply(raid).isEmpty()) it.remove();
        }
        if (raids.isEmpty()) worlds.remove(world);
    }

    void close(W world, R raid) {
        for (P p : new ArrayList<>(members.apply(raid))) remove.accept(raid, p);
        forget(world, raid);
    }

    private void forget(W world, R raid) {
        Set<R> raids = worlds.get(world);
        if (raids == null) return;
        raids.remove(raid);
        if (raids.isEmpty()) worlds.remove(world);
    }
}
