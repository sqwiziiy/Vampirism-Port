package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.vampirism.items.VampirismVampireSwordItem;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.List;

public final class SetSwordTrainedCommand {

    private SetSwordTrainedCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("setSwordTrained")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("train", FloatArgumentType.floatArg(0.0F))
                        .executes(context -> setTraining(context.getSource(),
                                List.of(context.getSource().getPlayerOrException()),
                                FloatArgumentType.getFloat(context, "train")))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(context -> setTraining(context.getSource(),
                                        EntityArgument.getPlayers(context, "players"),
                                        FloatArgumentType.getFloat(context, "train")))));
    }

    private static int setTraining(CommandSourceStack source, Collection<ServerPlayer> players, float train) {
        for (ServerPlayer player : players) {
            ItemStack held = player.getMainHandItem();
            if (held.getItem() instanceof VampirismVampireSwordItem sword) {
                sword.setTrained(held, player, train);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
            } else {
                source.sendSuccess(() -> Component.translatable("command.vampirism.test.swordtrained.nosword"), false);
            }
        }
        return 0;
    }
}
