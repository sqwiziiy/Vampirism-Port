package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.vampirism.api.entity.player.IFactionPlayer;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;

public final class ResetActionsCommand {

    private ResetActionsCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("resetActions")
                .requires(source -> source.hasPermission(3))
                .executes(context -> reset(context.getSource(),
                        java.util.List.of(context.getSource().getPlayerOrException())))
                .then(Commands.argument("players", EntityArgument.entities())
                        .executes(context -> reset(context.getSource(), EntityArgument.getPlayers(context, "players"))));
    }

    private static int reset(CommandSourceStack source, Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            if (!player.isAlive()) {
                continue;
            }
            FactionPlayerHandler.getCurrentFactionPlayer(player).ifPresent((IFactionPlayer<?> factionPlayer) -> {
                if (factionPlayer.getActionHandler() != null) {
                    factionPlayer.getActionHandler().resetTimers();
                    source.sendSuccess(() -> Component.translatable("command.vampirism.test.resetactions"), false);
                }
            });
        }
        return 0;
    }
}
