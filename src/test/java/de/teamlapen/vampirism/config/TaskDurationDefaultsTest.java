package de.teamlapen.vampirism.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TaskDurationDefaultsTest {

    @Test
    void taskTimeoutDefaultsMatchPinnedForgeMinutes() {
        assertEquals(120, VampirismConfig.BALANCE.taskDurationSinglePlayer.get());
        assertEquals(1440, VampirismConfig.BALANCE.taskDurationDedicatedServer.get());
    }
}
