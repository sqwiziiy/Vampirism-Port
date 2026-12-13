package de.teamlapen.vampirism.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.api.entity.player.actions.IAction;
import de.teamlapen.vampirism.command.arguments.ActionArgument;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

public class BindActionCommand extends BasicCommand {

    private static final int MAX_SHORTCUT = 3;

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("bind-action")
                .then(Commands.argument("shortcutnumber", IntegerArgumentType.integer(1, MAX_SHORTCUT))
                        .then(Commands.argument("action", ActionArgument.actions())
                                .executes(ctx -> bindAction(ctx,
                                        ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, "shortcutnumber"),
                                        ActionArgument.getAction(ctx, "action")))));
    }

    @SuppressWarnings("SameReturnValue")
    private static int bindAction(@NotNull CommandContext<CommandSourceStack> ctx,
                                  @NotNull Player player, int slot, @NotNull IAction<?> action) {
        FactionPlayerHandler.getOpt(player).ifPresent(handler ->
                handler.setBoundAction(slot - 1, action, true, true));
        ctx.getSource().sendSuccess(() -> Component.translatable("command.vampirism.base.bind_action.success", slot, action.getName()), false);
        return 0;
    }
}
