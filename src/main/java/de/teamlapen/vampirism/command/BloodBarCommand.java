package de.teamlapen.vampirism.command;

import com.google.common.collect.Lists;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.vampire.DrinkBloodContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public class BloodBarCommand extends BasicCommand {

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("bloodBar")
                .requires(ctx -> ctx.hasPermission(PERMISSION_LEVEL_CHEAT))
                .then(Commands.literal("fill")
                        .executes(ctx -> setBloodBar(Integer.MAX_VALUE,
                                Lists.newArrayList(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.players())
                                .executes(ctx -> setBloodBar(Integer.MAX_VALUE,
                                        EntityArgument.getPlayers(ctx, "player")))))
                .then(Commands.literal("empty")
                        .executes(ctx -> setBloodBar(0,
                                Lists.newArrayList(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("player", EntityArgument.players())
                                .executes(ctx -> setBloodBar(0,
                                        EntityArgument.getPlayers(ctx, "player")))))
                .then(Commands.literal("set")
                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                .executes(ctx -> setBloodBar(IntegerArgumentType.getInteger(ctx, "amount"),
                                        Lists.newArrayList(ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("player", EntityArgument.players())
                                        .executes(ctx -> setBloodBar(IntegerArgumentType.getInteger(ctx, "amount"),
                                                EntityArgument.getPlayers(ctx, "player"))))));
    }

    @SuppressWarnings("SameReturnValue")
    private static int setBloodBar(int amount, @NotNull Collection<ServerPlayer> players) {
        players.stream()
                .map(VampirePlayer::getOpt)
                .filter(opt -> opt.map(VampirePlayer::getLevel).orElse(0) > 0)
                .forEach(opt -> opt.ifPresent(vampire -> {
                    vampire.useBlood(Integer.MAX_VALUE, true);
                    vampire.drinkBlood(amount, 0, false, DrinkBloodContext.none());
                }));
        return 0;
    }
}
