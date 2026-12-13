package de.teamlapen.lib.network;

import de.teamlapen.lib.lib.network.ISyncable;
import de.teamlapen.vampirism.client.gui.screens.MinionAppearanceScreen;
import de.teamlapen.vampirism.client.gui.screens.MinionScreen;
import de.teamlapen.vampirism.client.gui.screens.MinionStatsScreen;
import de.teamlapen.vampirism.entity.minion.MinionInventoryAccess;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * Client-side handler for {@link ClientboundUpdateEntityPacket}.
 * Installed during client init.
 */
@Environment(EnvType.CLIENT)
public class ClientboundUpdateEntityPacketHandler {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean MINION_DEBUG = Boolean.getBoolean("vampirism.minionDebug");
    private static final DeferredEntitySyncQueue<ClientLevel, ClientboundUpdateEntityPacket> PENDING_ENTITY_SYNCS =
            new DeferredEntitySyncQueue<>(1024);

    public static void install() {
        ClientboundUpdateEntityPacket.clientHandler = ClientboundUpdateEntityPacketHandler::handle;
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> PENDING_ENTITY_SYNCS.clear());
    }

    private static void handle(@NotNull ClientboundUpdateEntityPacket message) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            LOGGER.error("Cannot handle update package because sending player entity is null. Message: {}", message);
            return;
        }
        ClientLevel clientLevel = Minecraft.getInstance().level;
        if (clientLevel == null) {
            LOGGER.error("Cannot handle entity update because client level is null. Message: {}", message);
            return;
        }
        Entity e = clientLevel.getEntity(message.getId());
        if (e == null) {
            if (message.isPlayerItself()) {
                LOGGER.error("Message is meant for player itself, but id mismatch {} {}. Loading anyway.", player.getId(), message.getId());
                e = player;
            } else {
                // Vanilla pairing and this custom full-state packet can be queued in
                // different client handlers. Keep the update until vanilla inserts
                // the entity into the current ClientLevel instead of dropping it.
                PENDING_ENTITY_SYNCS.discardOtherScopes(clientLevel);
                PENDING_ENTITY_SYNCS.defer(message.getId(), clientLevel, message);
                if (MINION_DEBUG) {
                    LOGGER.info("[VAMPIRISM MINION DEBUG] initial_entity_sync_deferred id={} pending={}",
                            message.getId(), PENDING_ENTITY_SYNCS.size());
                }
                return;
            }
        }
        if (e != null) {
            apply(message, e);
        }
    }

    /** Called after vanilla has inserted the entity from its pairing packet. */
    public static void onEntityAdded(int entityId) {
        Minecraft client = Minecraft.getInstance();
        ClientLevel clientLevel = client.level;
        if (clientLevel == null) return;
        PENDING_ENTITY_SYNCS.discardOtherScopes(clientLevel);
        var pendingUpdates = PENDING_ENTITY_SYNCS.takeAll(entityId, clientLevel);
        Entity entity = clientLevel.getEntity(entityId);
        if (!pendingUpdates.isEmpty() && entity != null) {
            for (ClientboundUpdateEntityPacket pending : pendingUpdates) {
                apply(pending, entity);
            }
            if (MINION_DEBUG) {
                LOGGER.info("[VAMPIRISM MINION DEBUG] deferred_entity_sync_applied id={} type={} uuid={}",
                        entityId, net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                        entity.getUUID());
            }
        }
    }

    private static void apply(@NotNull ClientboundUpdateEntityPacket message, @NotNull Entity entity) {
        if (message.getData() != null) {
            try {
                ((ISyncable) entity).loadUpdateFromNBT(message.getData());
            } catch (ClassCastException ex) {
                LOGGER.warn("Target entity {} does not implement ISyncable ({})", entity, ex);
            }
        }
        if (message.getCaps() != null) {
            for (String key : message.getCaps().getAllKeys()) {
                ClientboundUpdateEntityPacket.handleComponent(entity, new ResourceLocation(key), message.getCaps().getCompound(key));
            }
        }
        if (entity instanceof MinionInventoryAccess && Minecraft.getInstance().screen instanceof MinionStatsScreen statsScreen) {
            statsScreen.onMinionSynced();
            if (MINION_DEBUG) {
                boolean stillOpen = Minecraft.getInstance().screen instanceof MinionStatsScreen;
                LOGGER.info("[VAMPIRISM MINION DEBUG] stats_screen_still_open_after_reset={}", stillOpen);
            }
        } else if (entity instanceof MinionInventoryAccess && Minecraft.getInstance().screen instanceof MinionAppearanceScreen appearanceScreen) {
            appearanceScreen.onMinionSynced();
        } else if (entity instanceof MinionInventoryAccess && Minecraft.getInstance().screen instanceof MinionScreen minionScreen) {
            minionScreen.onMinionSynced();
        }
    }
}
