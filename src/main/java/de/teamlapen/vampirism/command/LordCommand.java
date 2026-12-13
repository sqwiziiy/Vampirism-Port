package de.teamlapen.vampirism.command;

import com.google.common.collect.Lists;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.api.entity.factions.IPlayableFaction;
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

public class LordCommand extends BasicCommand {
    private static final Logger LOGGER = LogManager.getLogger(LordCommand.class);
    private static final boolean LORD_DEBUG = Boolean.getBoolean("vampirism.lordDebug");

    private static final SimpleCommandExceptionType NO_FACTION =
            new SimpleCommandExceptionType(Component.translatable("command.vampirism.base.lord.no_faction"));
    private static final SimpleCommandExceptionType LEVEL_UP_FAILED =
            new SimpleCommandExceptionType(Component.translatable("command.vampirism.base.lord.level_failed"));
    private static final SimpleCommandExceptionType LORD_FAILED =
            new SimpleCommandExceptionType(Component.translatable("command.vampirism.base.lord.failed"));

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("lord-level")
                .requires(ctx -> ctx.hasPermission(PERMISSION_LEVEL_CHEAT))
                .then(Commands.argument("level", IntegerArgumentType.integer(0))
                        .executes(ctx -> setLevel(ctx, IntegerArgumentType.getInteger(ctx, "level"),
                                Lists.newArrayList(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.entities())
                                .executes(ctx -> setLevel(ctx, IntegerArgumentType.getInteger(ctx, "level"),
                                        EntityArgument.getPlayers(ctx, "player")))));
    }

    @SuppressWarnings("SameReturnValue")
    private static int setLevel(@NotNull CommandContext<CommandSourceStack> ctx, int level,
                                @NotNull Collection<ServerPlayer> players) throws CommandSyntaxException {
        for (ServerPlayer player : players) {
            FactionPlayerHandler handler = FactionPlayerHandler.getOpt(player).orElse(null);
            if (handler == null) throw NO_FACTION.create();
            IPlayableFaction<?> faction = handler.getCurrentFaction();
            if (faction == null) throw NO_FACTION.create();
            int oldFactionLevel = handler.getCurrentLevel();
            int oldLordLevel = handler.getLordLevel();
            int oldSkillPoints = handler.getCurrentFactionPlayer()
                    .map(factionPlayer -> factionPlayer.getSkillHandler().getMaxSkillPoints())
                    .orElse(0);
            int oldLeftPoints = handler.getCurrentFactionPlayer()
                    .map(factionPlayer -> factionPlayer.getSkillHandler().getLeftSkillPoints())
                    .orElse(0);
            int maxLevel = faction.getHighestReachableLevel();
            if (handler.getCurrentLevel() < maxLevel) {
                if (!handler.setFactionLevel(faction, maxLevel)) throw LEVEL_UP_FAILED.create();
            }
            level = Math.min(level, faction.getHighestLordLevel());
            if (handler.setLordLevel(level)) {
                int finalLevel = level;
                int newSkillPoints = handler.getCurrentFactionPlayer()
                        .map(factionPlayer -> factionPlayer.getSkillHandler().getMaxSkillPoints())
                        .orElse(0);
                int newLeftPoints = handler.getCurrentFactionPlayer()
                        .map(factionPlayer -> factionPlayer.getSkillHandler().getLeftSkillPoints())
                        .orElse(0);
                debug("command lord-level player={} faction={} oldFactionLevel={} newFactionLevel={} oldLordLevel={} newLordLevel={} maxSkillPointsBefore={} leftPointsBefore={} maxSkillPointsAfter={} leftPointsAfter={} deltaMax={}",
                        player.getGameProfile().getName(), faction.getID(), oldFactionLevel, handler.getCurrentLevel(),
                        oldLordLevel, handler.getLordLevel(), oldSkillPoints, oldLeftPoints, newSkillPoints, newLeftPoints,
                        newSkillPoints - oldSkillPoints);
                ctx.getSource().sendSuccess(() -> Component.translatable("command.vampirism.base.lord.successful",
                        player.getName(), faction.getName(), finalLevel), true);
            } else {
                throw LORD_FAILED.create();
            }
        }
        return 0;
    }

    private static void debug(@NotNull String message, Object... args) {
        if (LORD_DEBUG) {
            LOGGER.info("[VAMPIRISM LORD DEBUG] " + message, args);
        }
    }
}
