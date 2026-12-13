package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Client-side candidate status; only a present but invalid linked entity warrants a pre-request warning. */
final class MinionRecallStatus {
    private MinionRecallStatus() {
    }

    static @Nullable String forEntry(@NotNull PlayerMinionStorage.MinionEntry entry,
                                     boolean linkedEntityPresentOnClient,
                                     boolean linkedEntityValidForOwner) {
        if (entry.lifecycle() != PlayerMinionStorage.MinionLifecycle.ACTIVE) {
            return null;
        }
        if (entry.entityUuid() == null) {
            return "text.vampirism.minion.command.recall_entity_unavailable";
        }
        if (linkedEntityPresentOnClient && !linkedEntityValidForOwner) {
            return "text.vampirism.minion.command.recall_entity_invalid";
        }
        // A remotely unloaded entity is normal; the server decides whether recall succeeds.
        return null;
    }
}
