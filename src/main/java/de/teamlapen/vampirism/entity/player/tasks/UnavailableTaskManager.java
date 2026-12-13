package de.teamlapen.vampirism.entity.player.tasks;

import de.teamlapen.vampirism.api.entity.player.task.ITaskManager;
import de.teamlapen.vampirism.api.entity.player.task.Task;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Guarded no-op implementation for the deferred task runtime.
 */
public final class UnavailableTaskManager implements ITaskManager {

    private static final Logger LOGGER = LogManager.getLogger(UnavailableTaskManager.class);

    private final Player player;
    private final String factionName;
    private final Set<String> warnedMethods = ConcurrentHashMap.newKeySet();

    public UnavailableTaskManager(@NotNull Player player, @NotNull String factionName) {
        this.player = player;
        this.factionName = factionName;
    }

    @Override
    public void abortTask(UUID taskBoardId, @NotNull UUID taskInstance, boolean remove) {
        warn("abortTask", "taskBoard={}, task={}, remove={}", taskBoardId, taskInstance, remove);
    }

    @Override
    public void acceptTask(UUID taskBoardId, @NotNull UUID taskInstance) {
        warn("acceptTask", "taskBoard={}, task={}", taskBoardId, taskInstance);
    }

    @Override
    public void completeTask(UUID taskBoardId, @NotNull UUID taskInstance) {
        warn("completeTask", "taskBoard={}, task={}", taskBoardId, taskInstance);
    }

    @Override
    public boolean hasAvailableTasks(UUID taskBoardId) {
        warn("hasAvailableTasks", "taskBoard={}", taskBoardId);
        return false;
    }

    @Override
    public void openTaskMasterScreen(UUID taskBoardId) {
        warn("openTaskMasterScreen", "taskBoard={}", taskBoardId);
    }

    @Override
    public void openVampirismMenu() {
        warn("openVampirismMenu", "no task UI is registered");
    }

    @Override
    public void reset() {
        warn("reset", "ignored");
    }

    @Override
    public void resetTaskLists() {
        warn("resetTaskLists", "ignored");
    }

    @Override
    public void resetUniqueTask(ResourceKey<Task> task) {
        warn("resetUniqueTask", "task={}", task.location());
    }

    @Override
    public void updateTaskLists() {
        warn("updateTaskLists", "ignored");
    }

    @Override
    public boolean wasTaskCompleted(@NotNull ResourceKey<Task> task) {
        warn("wasTaskCompleted", "task={}", task.location());
        return false;
    }

    private void warn(String method, String detail, Object... args) {
        if (!warnedMethods.add(method)) {
            return;
        }
        LOGGER.warn("Task runtime is not ported yet for {} player {}. {}: {}",
                factionName,
                player.getGameProfile().getName(),
                method,
                format(detail, args));
    }

    private static String format(String template, Object... args) {
        String result = template;
        for (Object arg : args) {
            result = result.replaceFirst("\\{}", java.util.regex.Matcher.quoteReplacement(String.valueOf(arg)));
        }
        return result;
    }
}
