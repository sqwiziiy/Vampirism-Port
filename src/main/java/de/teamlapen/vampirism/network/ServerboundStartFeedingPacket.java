package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Client -> Server
 * Sent when the player presses the bite key and targets an entity or block.
 *
 * Phase 10Z: Entity target path only is active. Block-bite path (blood altar, etc.)
 * is decoded but ignored until block-bite targets are ported.
 *
 * Wire format (Forge-compatible):
 *   boolean isBlock  — true if targeting a block, false for entity
 *   if isBlock:  BlockPos
 *   if !isBlock: VarInt entityId
 */
public record ServerboundStartFeedingPacket(boolean isBlock, int entityId, BlockPos blockPos)
        implements IMessage.IServerBoundMessage {

    /** Convenience constructor for entity target. */
    public ServerboundStartFeedingPacket(int entityId) {
        this(false, entityId, BlockPos.ZERO);
    }

    /** Convenience constructor for block target. */
    public ServerboundStartFeedingPacket(BlockPos pos) {
        this(true, -1, pos);
    }

    static void encode(@NotNull ServerboundStartFeedingPacket msg, @NotNull FriendlyByteBuf buf) {
        if (msg.isBlock()) {
            buf.writeBoolean(true);
            buf.writeBlockPos(msg.blockPos());
        } else {
            buf.writeBoolean(false);
            buf.writeVarInt(msg.entityId());
        }
    }

    static @NotNull ServerboundStartFeedingPacket decode(@NotNull FriendlyByteBuf buf) {
        if (buf.readBoolean()) {
            return new ServerboundStartFeedingPacket(buf.readBlockPos());
        } else {
            return new ServerboundStartFeedingPacket(buf.readVarInt());
        }
    }

    static void handle(@NotNull ServerboundStartFeedingPacket msg, @NotNull ServerPlayer player) {
        if (msg.isBlock()) {
            VampirePlayer.getOpt(player).ifPresent(vampire -> vampire.biteBlock(msg.blockPos()));
            return;
        }
        VampirePlayer.getOpt(player).ifPresent(vampire -> vampire.biteEntity(msg.entityId()));
    }
}
