package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import de.teamlapen.vampirism.entity.minion.management.PlayerMinionStorage;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Packet for updating vampire player appearance and minion name/skin appearance.
 */
public record ServerboundAppearancePacket(int entityId, String name, int... data) implements IMessage.IServerBoundMessage {
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final int MAX_APPEARANCE_DATA_VALUES = 4;

    static void encode(@NotNull ServerboundAppearancePacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeUtf(msg.name);
        buf.writeVarInt(msg.data.length);
        for (int value : msg.data) {
            buf.writeVarInt(value);
        }
    }

    static @NotNull ServerboundAppearancePacket decode(@NotNull FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        String newName = buf.readUtf(MinionInventoryAccess.MAX_MINION_NAME_LENGTH);
        int dataLength = buf.readVarInt();
        if (dataLength < 0 || dataLength > MAX_APPEARANCE_DATA_VALUES) {
            throw new IllegalArgumentException("Invalid appearance data length: " + dataLength);
        }
        int[] data = new int[dataLength];
        for (int i = 0; i < data.length; i++) {
            data[i] = buf.readVarInt();
        }
        return new ServerboundAppearancePacket(entityId, newName, data);
    }

    static void handle(final @NotNull ServerboundAppearancePacket msg, @NotNull ServerPlayer sender) {
        Entity entity = sender.level().getEntity(msg.entityId);
        if (entity instanceof Player player) {
            if (player != sender || !Helper.isVampire(sender) || !isValidVampireAppearanceData(msg.data)) {
                return;
            }
            VampirePlayer.getOpt(player).ifPresent(vampire -> vampire.setSkinData(msg.data));
        } else if (entity instanceof MinionInventoryAccess minion) {
            int skin = msg.data.length > 0 ? msg.data[0] : minion.getMinionSkinType();
            int flags = msg.data.length > 1 ? msg.data[1] : 0;
            int hat = msg.data.length > 2 ? msg.data[2] : minion.getMinionHatType();
            debug("minion_appearance_packet_received player={} minion={} name={} skin={} flags={} hat={}",
                    sender.getGameProfile().getName(), entity.getUUID(), msg.name, skin, flags, hat);
            debug("settings_packet_received id=appearance player={} minion={}", sender.getGameProfile().getName(), entity.getUUID());
            debug("appearance_packet_received player={} minion={} skin={}", sender.getGameProfile().getName(), entity.getUUID(), skin);
            String reject = validate(sender, entity, minion);
            if (reject == null && !isValidSkin(minion, skin)) {
                reject = "invalid_skin";
            }
            if (reject == null && (flags & 0b1) == 1 && !minion.supportsLordSkin()) {
                reject = "lord_skin_unsupported";
            }
            if (reject != null) {
                sender.displayClientMessage(Component.translatable("text.vampirism.no_control_minion"), true);
                debug("minion_appearance_validate result=false reason={}", reject);
                debug("minion_skin_validate result=false reason={}", reject);
                debug("minion_use_lord_skin_validate result=false reason={}", reject);
                debug("settings_validate result=false reason={}", reject);
                debug("appearance_validate result=false reason={}", reject);
                return;
            }
            debug("minion_appearance_validate result=true reason=ok");
            debug("minion_skin_validate result=true reason=ok");
            debug("minion_use_lord_skin_validate result=true reason=ok");
            debug("settings_validate result=true reason=ok");
            debug("appearance_validate result=true reason=ok");
            String safeName = MinionInventoryAccess.sanitizeMinionName(msg.name);
            if (!safeName.equals(msg.name)) {
                debug("minion_name_invalid_data_guard source=packet reason=sanitized_input");
            }
            PlayerMinionStorage storage = PlayerMinionStorage.getOpt(sender).orElse(null);
            if (storage == null || !storage.updateCanonicalMinionName(minion, safeName, "appearance_packet")) {
                sender.displayClientMessage(Component.translatable("text.vampirism.no_control_minion"), true);
                debug("minion_appearance_validate result=false reason=canonical_slot_missing_or_stale");
                return;
            }
            minion.applyMinionAppearance(safeName, skin, flags, hat, "appearance_packet");
            debug("minion_skin_apply minion={} skin={}", entity.getUUID(), skin);
            debug("minion_use_lord_skin_apply enabled={}", (flags & 0b1) == 1);
            debug("minion_appearance_apply player={} minion={} skin={} flags={} hat={}",
                    sender.getGameProfile().getName(), entity.getUUID(), skin, flags, hat);
            debug("minion_appearance_storage_sync minion={}", entity.getUUID());
        }
    }

    private static String validate(@NotNull ServerPlayer player, @NotNull Entity entity, @NotNull MinionInventoryAccess minion) {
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

    private static boolean isValidSkin(@NotNull MinionInventoryAccess minion, int skin) {
        return skin >= 0 && skin <= minion.getMaxMinionSkinType();
    }

    private static boolean isValidVampireAppearanceData(int[] data) {
        return data.length <= MAX_APPEARANCE_DATA_VALUES
                && (data.length == 0 || data[0] >= 0 && data[0] < REFERENCE.FANG_TYPE_COUNT)
                && (data.length < 2 || data[1] >= 0 && data[1] < REFERENCE.EYE_TYPE_COUNT);
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger(ServerboundAppearancePacket.class)
                    .info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
