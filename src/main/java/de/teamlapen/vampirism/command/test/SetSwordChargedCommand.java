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

public final class SetSwordChargedCommand {

    private SetSwordChargedCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("setSwordCharged")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("charge", FloatArgumentType.floatArg(0.0F))
                        .executes(context -> setCharge(context.getSource(),
                                List.of(context.getSource().getPlayerOrException()),
                                FloatArgumentType.getFloat(context, "charge")))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(context -> setCharge(context.getSource(),
                                        EntityArgument.getPlayers(context, "players"),
                                        FloatArgumentType.getFloat(context, "charge")))));
    }

    private static int setCharge(CommandSourceStack source, Collection<ServerPlayer> players, float charge) {
        for (ServerPlayer player : players) {
            ItemStack held = player.getMainHandItem();
            if (held.getItem() instanceof VampirismVampireSwordItem sword) {
                sword.setCharged(held, charge);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
            } else {
                source.sendSuccess(() -> Component.translatable("command.vampirism.test.swordcharged.nosword"), false);
            }
        }
        return 0;
    }
}
