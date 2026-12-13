package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.management.MinionRecallService;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public record ServerboundCallSingleMinionPacket(@NotNull UUID minionUuid) implements IMessage.IServerBoundMessage {
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    static void encode(@NotNull ServerboundCallSingleMinionPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeUUID(msg.minionUuid);
    }

    static @NotNull ServerboundCallSingleMinionPacket decode(@NotNull FriendlyByteBuf buf) {
        return new ServerboundCallSingleMinionPacket(buf.readUUID());
    }

    static void handle(@NotNull ServerboundCallSingleMinionPacket msg, @NotNull ServerPlayer player) {
        debug("call_single_packet_received player={} minionId={}", player.getGameProfile().getName(), msg.minionUuid);
        if (FactionPlayerHandler.getOpt(player).map(FactionPlayerHandler::getLordLevel).orElse(0) <= 0) {
            reject(player, msg.minionUuid, "not_owner");
            return;
        }

        PlayerMinionStorage storage = PlayerMinionStorage.getOpt(player).orElse(null);
        if (storage == null) {
            reject(player, msg.minionUuid, "not_loaded");
            return;
        }
        PlayerMinionStorage.MinionEntry entry = storage.getMinionById(msg.minionUuid).orElse(null);
        if (entry == null) {
            reject(player, msg.minionUuid, "not_found");
            return;
        }
        if (entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.RECOVERING) {
            reject(player, msg.minionUuid, "no_loaded_minion");
            return;
        }
        if (entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.DEAD_READY) {
            reject(player, msg.minionUuid, "no_dead_minion");
            return;
        }
        if (entry.lifecycle() == PlayerMinionStorage.MinionLifecycle.COLLECTING) {
            debug("call_single_collecting_recall_request entry={}", entry.minionId());
            boolean restored = ServerboundSelectMinionTaskPacket.recallCollectingEntry(player, storage, entry, "packet_call_single_collecting");
            debug("call_single_collecting_recall_result entry={} success={}", entry.minionId(), restored);
            if (!restored) {
                player.displayClientMessage(Component.translatable("text.vampirism.minion.command.collecting_cannot_recall"), true);
                reject(player, msg.minionUuid, "not_loaded");
                return;
            }
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.collecting_ready"), true);
            return;
        }

        if (entry.entityUuid() == null) {
            reject(player, msg.minionUuid, "recall_unavailable");
            return;
        }
        Entity entity = findLoadedEntity(player, entry.entityUuid());
        if (entity == null) {
            MinionRecallService.RequestResult request = MinionRecallService.request(player, entry, true, "packet_call_single");
            if (request == MinionRecallService.RequestResult.QUEUED
                    || request == MinionRecallService.RequestResult.ALREADY_PENDING) {
                return;
            }
            reject(player, msg.minionUuid, "recall_unavailable");
            return;
        }
        if (!(entity instanceof MinionInventoryAccess minion)) {
            reject(player, msg.minionUuid, "not_found");
            return;
        }
        LivingEntity living = minion.asLivingEntity();
        if (!living.isAlive()) {
            reject(player, msg.minionUuid, "dead");
            return;
        }
        if (!minion.isOwnedBy(player)) {
            reject(player, msg.minionUuid, "not_owner");
            return;
        }
        if (!minion.canEditMinion(player)) {
            reject(player, msg.minionUuid, "wrong_faction");
            return;
        }

        debug("call_single_validate result=true reason=ok");
        if (MinionRecallService.recallLoadedEntity(player, storage, entry, entity, true, "packet_call_single")) {
            player.displayClientMessage(Component.translatable("text.vampirism.minion.command.recall_complete"), true);
        } else {
            reject(player, msg.minionUuid, "recall_unavailable");
        }
    }

    private static @Nullable Entity findLoadedEntity(@NotNull ServerPlayer player, @NotNull UUID uuid) {
        for (ServerLevel level : player.server.getAllLevels()) {
            Entity entity = level.getEntity(uuid);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private static void reject(@NotNull ServerPlayer player, @NotNull UUID uuid, @NotNull String reason) {
        debug("call_single_validate result=false reason={}", reason);
        debug("call_single_reject reason={}", reason);
        player.displayClientMessage(Component.translatable("text.vampirism.minion.command." + reason), true);
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger(ServerboundCallSingleMinionPacket.class)
                    .info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
