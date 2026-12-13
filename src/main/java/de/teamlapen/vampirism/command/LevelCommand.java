package de.teamlapen.vampirism.command;

import com.google.common.collect.Lists;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
import de.teamlapen.vampirism.command.arguments.FactionArgument;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public class LevelCommand extends BasicCommand {

    private static final Logger LOGGER = LogManager.getLogger(LevelCommand.class);

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("level")
                .requires(ctx -> ctx.hasPermission(PERMISSION_LEVEL_CHEAT))
                .then(Commands.argument("faction", FactionArgument.playableFactions())
                        .executes(ctx -> setLevel(ctx, FactionArgument.getPlayableFaction(ctx, "faction"), 1,
                                Lists.newArrayList(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("level", IntegerArgumentType.integer(0))
                                .executes(ctx -> setLevel(ctx, FactionArgument.getPlayableFaction(ctx, "faction"),
                                        IntegerArgumentType.getInteger(ctx, "level"),
                                        Lists.newArrayList(ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("player", EntityArgument.entities())
                                        .executes(ctx -> setLevel(ctx, FactionArgument.getPlayableFaction(ctx, "faction"),
                                                IntegerArgumentType.getInteger(ctx, "level"),
                                                EntityArgument.getPlayers(ctx, "player"))))))
                .then(Commands.literal("none")
                        .executes(ctx -> leaveFaction(Lists.newArrayList(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.entities())
                                .executes(ctx -> leaveFaction(EntityArgument.getPlayers(ctx, "player")))));
    }

    @SuppressWarnings("SameReturnValue")
    private static int setLevel(@NotNull CommandContext<CommandSourceStack> ctx,
                                @NotNull IPlayableFaction<?> faction, int level,
                                @NotNull Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            try {
                FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
                if (handler == null) continue;
                if (level == 0 && !handler.canLeaveFaction()) {
                    ctx.getSource().sendFailure(Component.translatable("command.vampirism.base.level.cant_leave",
                            players.size() > 1 ? player.getDisplayName() : "Player",
                            handler.getCurrentFaction() != null ? handler.getCurrentFaction().getName() : "?"));
                } else {
                    int targetLevel = Math.min(level, faction.getHighestReachableLevel());
                    if (handler.setFactionAndLevel(faction, targetLevel)) {
                        ctx.getSource().sendSuccess(() -> Component.translatable("command.vampirism.base.level.successful",
                                player.getName(), faction.getName(), targetLevel), true);
                    } else {
                        ctx.getSource().sendFailure(players.size() > 1
                                ? Component.translatable("command.vampirism.failed_to_execute.players", player.getDisplayName())
                                : Component.translatable("command.vampirism.failed_to_execute"));
                    }
                }
            } catch (Exception ex) {
                LOGGER.error("Failed to set Vampirism faction level {} for player {} in faction {}",
                        level, player.getGameProfile().getName(), faction.getID(), ex);
                String message = ex.getMessage() == null
                        ? ex.getClass().getSimpleName()
                        : ex.getClass().getSimpleName() + ": " + ex.getMessage();
                ctx.getSource().sendFailure(Component.literal("Failed to set Vampirism level: " + message));
            }
        }
        return 0;
    }

    @SuppressWarnings("SameReturnValue")
    private static int leaveFaction(@NotNull Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
            if (handler == null) {
                LOGGER.warn("Cannot leave faction for player {} - no FactionPlayerHandler found", player.getGameProfile().getName());
                continue;
            }
            
            IPlayableFaction<?> oldFaction = handler.getCurrentFaction();
            if (oldFaction == null) {
                LOGGER.info("Player {} is not in any faction", player.getGameProfile().getName());
                continue;
            }
            
            if (!handler.canLeaveFaction()) {
                LOGGER.info("Player {} cannot leave faction {} - prevented by faction player",
                        player.getGameProfile().getName(), oldFaction.getID());
                continue;
            }
            
            boolean success = handler.setFactionAndLevel(null, 0);
            LOGGER.info("Leave faction for player {}: {} (was in {})",
                    player.getGameProfile().getName(), success ? "SUCCESS" : "FAILED", oldFaction.getID());
        }
        return 0;
    }
}
