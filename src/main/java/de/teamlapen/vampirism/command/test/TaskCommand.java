package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.core.ModTags;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

public final class TaskCommand {

    private TaskCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("tasks")
                .then(taskOperation("clear", TaskCommand::clear))
                .then(taskOperation("refreshTaskList", TaskCommand::refresh))
                .then(taskOperation("resetTaskList", TaskCommand::resetLists))
                .then(taskOperation("resetLordTasks", TaskCommand::resetLordTasks));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> taskOperation(
            String name, Consumer<ServerPlayer> operation) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(3))
                .executes(context -> {
                    operation.accept(context.getSource().getPlayerOrException());
                    return 0;
                })
                .then(Commands.argument("players", EntityArgument.players())
                        .executes(context -> {
                            Collection<ServerPlayer> players = EntityArgument.getPlayers(context, "players");
                            players.forEach(operation);
                            return 0;
                        }));
    }

    private static void clear(ServerPlayer player) {
        FactionPlayerHandler.getCurrentFactionPlayer(player)
                .ifPresent(factionPlayer -> factionPlayer.getTaskManager().reset());
    }

    private static void refresh(ServerPlayer player) {
        FactionPlayerHandler.getCurrentFactionPlayer(player)
                .ifPresent(factionPlayer -> factionPlayer.getTaskManager().updateTaskLists());
    }

    private static void resetLists(ServerPlayer player) {
        FactionPlayerHandler.getCurrentFactionPlayer(player)
                .ifPresent(factionPlayer -> factionPlayer.getTaskManager().resetTaskLists());
    }

    private static void resetLordTasks(ServerPlayer player) {
        FactionPlayerHandler.getCurrentFactionPlayer(player).ifPresent(factionPlayer -> {
            var taskManager = factionPlayer.getTaskManager();
            player.level().registryAccess().registryOrThrow(VampirismRegistries.TASK_ID)
                    .getTagOrEmpty(ModTags.Tasks.AWARDS_LORD_LEVEL)
                    .forEach(holder -> holder.unwrapKey().ifPresent(taskManager::resetUniqueTask));
        });
    }
}
