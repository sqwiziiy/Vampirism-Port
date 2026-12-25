package de.teamlapen.vampirism.blockentity;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RaidBarAudienceTest {
    // Deliberately model equal network IDs on distinct player incarnations.
    // Membership is a HashSet, as in vanilla ServerBossEvent, NOT an identity set.
    private record Viewer(int entityId) {}
    private static final class Bar {
        final Set<Viewer> viewers = new HashSet<>();
        final List<Viewer> adds = new ArrayList<>();
        final List<Viewer> removes = new ArrayList<>();
        void add(Viewer p) { assertTrue(viewers.add(p)); adds.add(p); }
        void remove(Viewer p) { assertTrue(viewers.remove(p)); removes.add(p); }
    }
    private final Object overworld = new Object();
    private final Object nether = new Object();
    private final Bar a = new Bar();
    private final Bar b = new Bar();
    private final Viewer first = new Viewer(11);
    private final Viewer second = new Viewer(22);
    private final RaidBarAudience<Object, Bar, Viewer> hud =
            new RaidBarAudience<>(bar -> bar.viewers, Bar::add, Bar::remove);

    @Test
    void sameViewersGetOneAddAndDepartingViewersOneRemove() {
        hud.update(overworld, a, List.of(first, second, first));
        hud.update(overworld, a, List.of(second, first));
        assertEquals(2, a.adds.size());
        hud.update(overworld, a, List.of(second));
        assertEquals(List.of(first), a.removes);
        assertEquals(Set.of(second), a.viewers);
    }

    @Test
    void respawnReplacesEqualNetworkIdAndLateLogoutCannotDetachReplacement() {
        Viewer respawned = new Viewer(first.entityId());
        hud.update(overworld, a, List.of(first));
        hud.update(overworld, a, List.of(respawned));
        assertSame(first, a.removes.get(0));
        assertSame(respawned, a.adds.get(1));
        hud.removeIf(overworld, (bar, viewer) -> viewer == first);
        assertSame(respawned, a.viewers.iterator().next());
        hud.close(overworld, a);
        assertSame(respawned, a.removes.get(1));
    }

    @Test
    void deathFarRespawnUnloadReturnAndFinishLeavesNoOldPacketId() {
        hud.update(overworld, a, List.of(first, second));
        hud.removeIf(overworld, (bar, viewer) -> viewer == first); // death
        // Chunk unload also removes the display for the other spectator of this raid.
        hud.close(overworld, a);
        assertEquals(2, a.removes.size());
        assertTrue(a.viewers.isEmpty());
        Viewer returned = new Viewer(first.entityId());
        hud.update(overworld, b, List.of(returned)); // new event after reload
        hud.close(overworld, a);                     // stale cleanup cannot touch b
        assertEquals(1, b.viewers.size());
        hud.close(overworld, b);                     // victory or abort
        hud.close(overworld, b);
        assertEquals(1, b.removes.size());
        assertTrue(b.viewers.isEmpty());
    }

    @Test
    void rangePruneWorksEvenWhenRaidIsNotTickingAndPreservesOtherRaid() {
        hud.update(overworld, a, List.of(first, second));
        hud.update(overworld, b, List.of(first, second));
        hud.removeIf(overworld, (bar, viewer) -> bar == a && viewer == first);
        hud.removeIf(overworld, (bar, viewer) -> bar == a && viewer == first);
        assertEquals(List.of(first), a.removes);
        assertEquals(Set.of(second), a.viewers);
        assertEquals(2, b.viewers.size());
        hud.update(overworld, a, List.of(first, second));
        assertEquals(3, a.adds.size());              // just one new ADD on re-entry
    }

    @Test
    void dimensionChangeAndWorldTeardownAreScoped() {
        hud.update(overworld, a, List.of(first, second));
        hud.update(nether, b, List.of(first));
        hud.removeIf(overworld, (bar, viewer) -> viewer == first);
        assertEquals(Set.of(first), b.viewers);
        hud.removeIf(overworld, (bar, viewer) -> true);
        assertTrue(a.viewers.isEmpty());
        hud.removeIf(overworld, (bar, viewer) -> fail("empty world retained a viewer"));
        assertEquals(Set.of(first), b.viewers);
        hud.removeIf(nether, (bar, viewer) -> true);
        assertEquals(List.of(first), b.removes);
    }
}
