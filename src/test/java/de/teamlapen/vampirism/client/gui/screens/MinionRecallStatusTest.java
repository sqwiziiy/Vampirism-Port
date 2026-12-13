package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.entity.minion.MinionCommandState;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallLocation;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MinionRecallStatusTest {
    private static final String ENTITY_UNAVAILABLE = "text.vampirism.minion.command.recall_entity_unavailable";
    private static final String ENTITY_INVALID = "text.vampirism.minion.command.recall_entity_invalid";

    @Test
    void activeUnloadedEntryHasNoPreemptiveStatusWhenClientLocationIsMissing() {
        assertNull(MinionRecallStatus.forEntry(activeEntry(UUID.randomUUID(), null), false, false));
    }

    @Test
    void activeUnloadedEntryHasNoPreemptiveStatusFromAStaleLocationHint() {
        MinionRecallLocation staleHint = new MinionRecallLocation(new ResourceLocation("minecraft", "overworld"), 4, -7);
        assertNull(MinionRecallStatus.forEntry(activeEntry(UUID.randomUUID(), staleHint), false, false));
    }

    @Test
    void activeLoadedValidEntityHasNoPreemptiveStatus() {
        assertNull(MinionRecallStatus.forEntry(activeEntry(UUID.randomUUID(), null), true, true));
    }

    @Test
    void missingOrInvalidEntityIdentityHasADistinctStatus() {
        assertEquals(ENTITY_UNAVAILABLE, MinionRecallStatus.forEntry(activeEntry(null, null), false, false));
        assertEquals(ENTITY_INVALID, MinionRecallStatus.forEntry(activeEntry(UUID.randomUUID(), null), true, false));
    }

    @Test
    void nonActiveLifecycleDoesNotUseAnActiveRecallStatus() {
        PlayerMinionStorage.MinionEntry recovering = activeEntry(UUID.randomUUID(), null)
                .withLifecycle(PlayerMinionStorage.MinionLifecycle.RECOVERING, 40, "Test Minion");
        assertNull(MinionRecallStatus.forEntry(recovering, false, false));
    }

    private static PlayerMinionStorage.MinionEntry activeEntry(UUID entityUuid, MinionRecallLocation location) {
        return new PlayerMinionStorage.MinionEntry(
                UUID.randomUUID(), UUID.randomUUID(), new ResourceLocation("vampirism", "vampire"),
                new ResourceLocation("vampirism", "vampire_minion"), entityUuid, 0, MinionCommandState.STAY,
                false, 0L, PlayerMinionStorage.MinionLifecycle.ACTIVE, 0, null, null, null, 0, location,
                PlayerMinionStorage.MinionNameState.UNKNOWN, null);
    }
}
