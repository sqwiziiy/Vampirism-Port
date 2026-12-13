package de.teamlapen.lib.network;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DeferredEntitySyncQueueTest {
    @Test
    void appliesDeferredUpdateOnlyAfterMatchingEntityAndLevelArrive() {
        DeferredEntitySyncQueue<Object, String> queue = new DeferredEntitySyncQueue<>(4);
        Object currentLevel = new Object();
        Object otherLevel = new Object();
        String packet = "full-minion-update";

        queue.defer(17, currentLevel, packet);

        assertEquals(List.of(), queue.takeAll(18, currentLevel));
        assertEquals(List.of(), queue.takeAll(17, otherLevel));
        assertEquals(0, queue.size());

        queue.defer(17, currentLevel, packet);
        assertEquals(List.of(packet), queue.takeAll(17, currentLevel));
        assertEquals(List.of(), queue.takeAll(17, currentLevel), "pending updates must be applied at most once");
    }

    @Test
    void preservesFullAndLaterPartialUpdatesInArrivalOrder() {
        DeferredEntitySyncQueue<Object, String> queue = new DeferredEntitySyncQueue<>(4);
        Object level = new Object();
        queue.defer(17, level, "full:inventory-and-owner");
        queue.defer(17, level, "partial:task");

        assertEquals(List.of("full:inventory-and-owner", "partial:task"), queue.takeAll(17, level));
        assertEquals(0, queue.size());
    }

    @Test
    void queueRemainsBoundedAndDiscardsOldWorldScope() {
        DeferredEntitySyncQueue<Object, String> queue = new DeferredEntitySyncQueue<>(2);
        Object oldLevel = new Object();
        Object currentLevel = new Object();
        queue.defer(1, oldLevel, "old-1");
        queue.defer(2, oldLevel, "old-2");
        queue.defer(3, oldLevel, "old-3");
        assertEquals(2, queue.size());

        queue.discardOtherScopes(currentLevel);
        assertEquals(0, queue.size());
    }

    @Test
    void capacityEvictionDropsWholeEntitySequenceInsteadOfAnOrphanedPartialUpdate() {
        DeferredEntitySyncQueue<Object, String> queue = new DeferredEntitySyncQueue<>(2);
        Object level = new Object();
        queue.defer(1, level, "full");
        queue.defer(1, level, "partial");
        queue.defer(2, level, "other-entity");

        assertEquals(1, queue.size());
        assertEquals(List.of(), queue.takeAll(1, level), "overflow must not retain an incomplete tail");
        assertEquals(List.of("other-entity"), queue.takeAll(2, level));
        assertEquals(0, queue.size());
    }
}
