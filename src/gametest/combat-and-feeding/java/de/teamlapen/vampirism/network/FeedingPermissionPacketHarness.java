package de.teamlapen.vampirism.network;

import net.minecraft.server.level.ServerPlayer;

/** Test-only bridge to the package-private production packet dispatcher. */
public final class FeedingPermissionPacketHarness {
    private FeedingPermissionPacketHarness() {
    }

    public static void dispatch(ServerboundStartFeedingPacket packet, ServerPlayer player) {
        ServerboundStartFeedingPacket.handle(packet, player);
    }
}
