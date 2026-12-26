package de.teamlapen.vampirism.client.gui.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises the exact queue-drain and hold state machine without starting GLFW. */
class HudEditorAccessTest {
    private static final class Queue {
        int count;
        boolean consumeClick() {
            if (count == 0) return false;
            --count;
            return true;
        }
        void pressTwice() { count += 2; }
    }

    @Test void unboundShortcutNeverOpensAndDrainsQueue() {
        var queue = new Queue();
        var gate = new HudEditorAccess.Shortcut(queue::consumeClick);
        queue.pressTwice();
        assertFalse(gate.poll(true, true, true));
        assertEquals(0, queue.count);
    }

    @Test void oneOpenEvenWithQueuedRepeatAndHeldKeyAcrossEditorClose() {
        var queue = new Queue();
        var gate = new HudEditorAccess.Shortcut(queue::consumeClick);
        queue.pressTwice();
        assertTrue(gate.poll(false, true, true));
        assertEquals(0, queue.count);
        queue.pressTwice();
        assertFalse(gate.poll(false, false, true)); // Existing screen
        queue.pressTwice();
        assertFalse(gate.poll(false, true, true));  // Manual close while shortcut still held
        assertEquals(0, queue.count);
        assertFalse(gate.poll(false, true, false)); // key release
        queue.pressTwice();
        assertTrue(gate.poll(false, true, true));   // New press
    }

    @Test void pressesInMenusChatLoadingAndNoPlayerAreDrainedNotReplayed() {
        var queue = new Queue();
        var gate = new HudEditorAccess.Shortcut(queue::consumeClick);
        for (int i = 0; i < 4; i++) {
            queue.pressTwice();
            assertFalse(gate.poll(false, false, false));
            assertFalse(gate.poll(false, true, false));
            assertEquals(0, queue.count);
        }
        // Physical press made while a screen is open even if that screen never queues it.
        assertFalse(gate.poll(false, false, true));
        queue.pressTwice();
        assertFalse(gate.poll(false, true, true));
        assertFalse(gate.poll(false, true, false));
        queue.pressTwice();
        assertTrue(gate.poll(false, true, false)); // quick tap between ticks
    }

    @Test void rawScancodeHoldDoesNotTreatReleaseAllAsPhysicalRelease() {
        var scan = new HudEditorAccess.ScanHold();
        int key = 42;
        assertTrue(scan.held(key, true, true));
        scan.screenOpened();
        assertTrue(scan.held(key, false, false)); // mapping cleared on open
        assertTrue(scan.held(key, false, true));  // still held when screen closes
        assertTrue(scan.held(key, true, true));   // normal repeat after close
        scan.screenKey(key, false, false);       // another key; ignored
        assertTrue(scan.held(key, true, true));
        assertFalse(scan.held(key, false, true)); // observed real gameplay release
        scan.screenKey(key, true, true);
        assertTrue(scan.held(key, false, false));
        scan.screenKey(key, true, false);        // real release received inside screen
        assertFalse(scan.held(key, false, false));
        scan.screenKey(key, true, true);
        scan.focusLost();
        assertFalse(scan.held(key, false, true));
        scan.screenKey(key, true, true);
        assertFalse(scan.held(43, false, true));  // rebind
    }
}
