package de.teamlapen.vampirism.entity.player.sync;

import de.teamlapen.vampirism.entity.player.PlayerComponentSyncPayload;
import dev.onyxstudios.cca.api.v3.component.sync.AutoSyncedComponent;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Captures the production CCA component writer into an isolated synthetic recipient buffer. */
public final class SyncPrivacyGameTestSupport {
    private SyncPrivacyGameTestSupport() {
    }

    public static Captured capture(AutoSyncedComponent component, ServerPlayer recipient) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            component.writeSyncPacket(buffer, recipient);
            int bytes = buffer.readableBytes();
            PlayerComponentSyncPayload.Decoded decoded = PlayerComponentSyncPayload.readAny(buffer);
            if (decoded == null) {
                throw new AssertionError("production component writer returned an invalid sync envelope");
            }
            return new Captured(decoded, bytes);
        } finally {
            buffer.release();
        }
    }

    public record Captured(PlayerComponentSyncPayload.Decoded payload, int byteCount) {
    }
}
