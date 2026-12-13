package de.teamlapen.vampirism.network;

import de.teamlapen.lib.network.IMessage;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public record ServerboundUpgradeMinionStatPacket(int entityId, int statId) implements IMessage.IServerBoundMessage {
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");

    static void encode(@NotNull ServerboundUpgradeMinionStatPacket msg, @NotNull FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeVarInt(msg.statId);
    }

    static @NotNull ServerboundUpgradeMinionStatPacket decode(@NotNull FriendlyByteBuf buf) {
        return new ServerboundUpgradeMinionStatPacket(buf.readVarInt(), buf.readVarInt());
    }

    static void handle(@NotNull ServerboundUpgradeMinionStatPacket msg, @NotNull ServerPlayer player) {
        boolean isReset = msg.statId == -1;
        Entity entity = player.level().getEntity(msg.entityId);
        if (!(entity instanceof MinionInventoryAccess minion)) {
            if (isReset) {
                debug("stats_reset_reject reason=not_loaded");
            }
            debug("upgrade rejected player={} entity={} stat={} reason=no_minion", player.getGameProfile().getName(), msg.entityId, msg.statId);
            return;
        }
        if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
            if (isReset) {
                debug("stats_reset_reject reason=not_loaded");
            }
            debug("upgrade rejected player={} entity={} stat={} reason=dead_or_invalid", player.getGameProfile().getName(), msg.entityId, msg.statId);
            return;
        }
        if (!minion.isOwnedBy(player)) {
            player.displayClientMessage(Component.translatable("text.vampirism.no_control_minion"), true);
            if (isReset) {
                debug("stats_reset_reject reason=not_owner");
            }
            debug("upgrade rejected player={} entity={} stat={} reason=not_owner owner={}",
                    player.getGameProfile().getName(), msg.entityId, msg.statId, minion.getOwnerUUID().orElse(null));
            return;
        }
        if (!minion.canEditMinion(player)) {
            player.displayClientMessage(Component.translatable("text.vampirism.no_control_minion"), true);
            if (isReset) {
                debug("stats_reset_reject reason=wrong_faction");
            }
            debug("upgrade rejected player={} entity={} stat={} reason=cannot_edit faction={}",
                    player.getGameProfile().getName(), msg.entityId, msg.statId, minion.getMinionFaction().getID());
            return;
        }
        int oldMinionLevel = minion.getMinionLevel();
        int oldInventoryLevel = minion.getInventoryLevel();
        int oldHealthLevel = minion.getHealthLevel();
        int oldStrengthLevel = minion.getStrengthLevel();
        int oldExtraStatLevel = minion.getExtraStatLevel();
        int oldRemaining = minion.getRemainingStatPoints();
        float oldCurrentHealth = living.getHealth();
        int oldPlayerPotionCount = 0;
        int oldMinionPotionCount = 0;
        if (isReset) {
            debug("stats_reset_packet_received player={} minion={}", player.getGameProfile().getName(), entity.getUUID());
            debug("stats_reset_requirement potionRequired=true");
            boolean playerHasPotion = minion.hasOblivionPotionInPlayerInventory(player);
            boolean minionHasPotion = minion.hasOblivionPotionInMinionInventory();
            debug("stats_reset_potion_search playerHas={} minionHas={}", playerHasPotion, minionHasPotion);
            if (!minion.hasUsedSkillPoints()) {
                player.displayClientMessage(Component.translatable("text.vampirism.minion.reset_already_base"), true);
                debug("stats_reset_reject reason=already_base");
                return;
            }
            if (!playerHasPotion && !minionHasPotion) {
                player.displayClientMessage(Component.translatable("text.vampirism.minion.reset_req", ModItems.OBLIVION_POTION.getDescription()), true);
                debug("stats_reset_reject reason=missing_potion");
                return;
            }
            oldPlayerPotionCount = countPotionInPlayerInventory(player);
            oldMinionPotionCount = countPotionInMinionInventory(minion);
            debug("stats_reset_before level={} inv={} health={} damage={} speed/resource={} points={} currentHealth={}",
                    oldMinionLevel, oldInventoryLevel, oldHealthLevel, oldStrengthLevel, oldExtraStatLevel, oldRemaining, oldCurrentHealth);
        }
        boolean changed = minion.upgradeMinionStat(msg.statId, player);
        if (changed) {
            minion.syncToTrackingPlayers();
            if (isReset) {
                debug("stats_reset_sync_sent");
            }
        } else if (isReset) {
            debug("stats_reset_reject reason=already_base");
        }
        debug("upgrade player={} entity={} stat={} changed={} level={}->{} stats={}/{}/{}/{} -> {}/{}/{}/{} remaining={} -> {}",
                player.getGameProfile().getName(), msg.entityId, msg.statId, changed,
                oldMinionLevel, minion.getMinionLevel(),
                oldInventoryLevel, oldHealthLevel, oldStrengthLevel, oldExtraStatLevel,
                minion.getInventoryLevel(), minion.getHealthLevel(), minion.getStrengthLevel(), minion.getExtraStatLevel(),
                oldRemaining, minion.getRemainingStatPoints());
        if (isReset) {
            int playerPotionAfter = countPotionInPlayerInventory(player);
            int minionPotionAfter = countPotionInMinionInventory(minion);
            String source = "none";
            if (oldMinionPotionCount > minionPotionAfter) {
                source = "minion";
            } else if (oldPlayerPotionCount > playerPotionAfter) {
                source = "player";
            }
            debug("stats_reset_consumed_potion source={}", source);
            debug("stats_reset_after level={} inv={} health={} damage={} speed/resource={} points={} currentHealth={}",
                    minion.getMinionLevel(), minion.getInventoryLevel(), minion.getHealthLevel(), minion.getStrengthLevel(),
                    minion.getExtraStatLevel(), minion.getRemainingStatPoints(), living.getHealth());
        }
    }

    private static int countPotionInPlayerInventory(@NotNull ServerPlayer player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.OBLIVION_POTION)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static int countPotionInMinionInventory(@NotNull MinionInventoryAccess minion) {
        int count = 0;
        for (int i = 0; i < minion.getMinionInventory().getContainerSize(); i++) {
            ItemStack stack = minion.getMinionInventory().getItem(i);
            if (stack.is(ModItems.OBLIVION_POTION)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (MINION_DEBUG) {
            org.apache.logging.log4j.LogManager.getLogger(ServerboundUpgradeMinionStatPacket.class)
                    .info("[VAMPIRISM MINION DEBUG] " + message, args);
        }
    }
}
