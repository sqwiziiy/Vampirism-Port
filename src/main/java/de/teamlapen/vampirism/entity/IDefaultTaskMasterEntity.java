package de.teamlapen.vampirism.entity;

import de.teamlapen.vampirism.api.entity.ITaskMasterEntity;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.entity.ai.goals.ForceLookEntityGoal;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.inventory.TaskBoardMenu;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * Default implementation for TaskMaster entities.
 * Provides interaction logic when player interacts with TaskMaster.
 *
 * Phase 25Q: Fully functional - opens TaskBoardMenu and generates tasks.
 */
public interface IDefaultTaskMasterEntity extends ForceLookEntityGoal.TaskOwner, ITaskMasterEntity {
    Logger LOGGER = LogManager.getLogger(IDefaultTaskMasterEntity.class);
    boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");
    Component NO_TASK = Component.translatable("text.vampirism.taskmaster.no_tasks");

    /**
     * Process interaction with player.
     * Phase 25Q: Opens TaskBoardMenu for faction players with available tasks.
     *
     * @param playerEntity The player interacting
     * @param entity The TaskMaster entity
     * @return true if interaction was successful, false otherwise
     */
    default boolean processInteraction(@NotNull Player playerEntity, @NotNull Entity entity) {
        Optional<IFactionPlayer<?>> factionPlayer = FactionPlayerHandler.getOpt(playerEntity)
                .map(FactionPlayerHandler::getCurrentFactionPlayer)
                .filter(Optional::isPresent)
                .map(Optional::get);
        boolean hasTasks = factionPlayer
                .map(IFactionPlayer::getTaskManager)
                .map(taskManager -> taskManager.hasAvailableTasks(entity.getUUID()))
                .orElse(false);
        debug("interaction entity={} player={} faction={} level={} lordLevel={} hasTasks={}",
                entity.getUUID(), playerEntity.getGameProfile().getName(),
                factionPlayer.map(fp -> fp.getFaction().getID().toString()).orElse("<none>"),
                factionPlayer.map(IFactionPlayer::getLevel).orElse(-1),
                FactionPlayerHandler.getOpt(playerEntity).map(FactionPlayerHandler::getLordLevel).orElse(0),
                hasTasks);
        if (hasTasks) {
            OptionalInt containerIdOpt = playerEntity.openMenu(new SimpleMenuProvider((containerId, playerInventory, player) -> new TaskBoardMenu(containerId, playerInventory), entity.getDisplayName().plainCopy()));
            if (containerIdOpt.isPresent()) {
                FactionPlayerHandler.getOpt(playerEntity).ifPresent(factionPlayerHandler -> factionPlayerHandler.getCurrentFactionPlayer().ifPresent(iFactionPlayer -> {
                    iFactionPlayer.getTaskManager().openTaskMasterScreen(entity.getUUID());
                }));
                debug("menu open entity={} player={} container={}", entity.getUUID(), playerEntity.getGameProfile().getName(), containerIdOpt.getAsInt());
                return true;
            }
            debug("menu open failed entity={} player={}", entity.getUUID(), playerEntity.getGameProfile().getName());
        } else {
            playerEntity.displayClientMessage(NO_TASK, true);
        }
        return false;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (LORD_DEBUG) {
            LOGGER.info("[VAMPIRISM LORD DEBUG] representative " + message, args);
        }
    }

    @Environment(EnvType.CLIENT)
    default void setLookAtPlayer(@NotNull Player player) {
    }
}
