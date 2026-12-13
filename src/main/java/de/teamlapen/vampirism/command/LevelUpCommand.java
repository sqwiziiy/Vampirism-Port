package de.teamlapen.vampirism.command;

import com.google.common.collect.Lists;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public class LevelUpCommand extends BasicCommand {

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("levelup")
                .requires(ctx -> ctx.hasPermission(PERMISSION_LEVEL_CHEAT))
                .executes(ctx -> levelUp(ctx, Lists.newArrayList(ctx.getSource().getPlayerOrException())))
                .then(Commands.argument("player", EntityArgument.entities())
                        .executes(ctx -> levelUp(ctx, EntityArgument.getPlayers(ctx, "player"))));
    }

    @SuppressWarnings("SameReturnValue")
    private static int levelUp(@NotNull CommandContext<CommandSourceStack> ctx,
                               @NotNull Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
            if (handler == null) continue;
            if (handler.getCurrentLevel() == 0) {
                ctx.getSource().sendFailure(Component.translatable("command.vampirism.base.levelup.nofaction",
                        players.size() > 1 ? player.getDisplayName() : "Player"));
            } else if (handler.getCurrentFaction() != null
                    && handler.getCurrentLevel() == handler.getCurrentFaction().getHighestReachableLevel()) {
                ctx.getSource().sendSuccess(() -> Component.translatable("command.vampirism.base.levelup.max",
                        players.size() > 1 ? player.getDisplayName() : "Player"), true);
            } else if (handler.getCurrentFaction() != null
                    && handler.setFactionAndLevel(handler.getCurrentFaction(), handler.getCurrentLevel() + 1)) {
                ctx.getSource().sendSuccess(() -> Component.translatable("command.vampirism.base.levelup.newlevel",
                        player.getName(), handler.getCurrentFaction().getName(), handler.getCurrentLevel()), true);
            } else {
                ctx.getSource().sendFailure(players.size() > 1
                        ? Component.translatable("command.vampirism.failed_to_execute.players", player.getDisplayName())
                        : Component.translatable("command.vampirism.failed_to_execute"));
            }
        }
        return 0;
    }
}
