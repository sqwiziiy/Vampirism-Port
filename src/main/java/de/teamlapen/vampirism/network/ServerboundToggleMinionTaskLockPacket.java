package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

public record ServerboundToggleMinionTaskLockPacket(int entityId, boolean locked) implements IMessage.IServerBoundMessage {
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    static void encode(@NotNull ServerboundToggleMinionTaskLockPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeBoolean(msg.locked);
    }

    static @NotNull ServerboundToggleMinionTaskLockPacket decode(@NotNull FriendlyByteBuf buf) {
        return new ServerboundToggleMinionTaskLockPacket(buf.readVarInt(), buf.readBoolean());
    }

    static void handle(@NotNull ServerboundToggleMinionTaskLockPacket msg, @NotNull ServerPlayer player) {
        debug("settings_packet_received id=toggle_minion_task_lock player={} minion={}", player.getGameProfile().getName(), msg.entityId);
        debug("task_lock_packet_received player={} minion={}", player.getGameProfile().getName(), msg.entityId);
        Entity entity = player.level().getEntity(msg.entityId);
        String reject = validate(player, entity);
        if (reject != null) {
            player.displayClientMessage(Component.translatable("text.vampirism.no_control_minion"), true);
            debug("settings_validate result=false reason={}", reject);
            debug("task_lock_validate result=false reason={}", reject);
            return;
        }
        MinionInventoryAccess minion = (MinionInventoryAccess) entity;
        debug("settings_validate result=true reason=ok");
        debug("task_lock_validate result=true reason=ok");
        minion.setTaskLocked(msg.locked, "settings_packet");
    }

    private static String validate(@NotNull ServerPlayer player, Entity entity) {
        if (!(entity instanceof MinionInventoryAccess minion)) {
            return "not_loaded";
        }
        if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
            return "dead";
        }
        if (!minion.isOwnedBy(player)) {
            return "not_owner";
        }
        if (!minion.canEditMinion(player)) {
            return "wrong_faction";
        }
        return null;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger(ServerboundToggleMinionTaskLockPacket.class)
                    .info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
