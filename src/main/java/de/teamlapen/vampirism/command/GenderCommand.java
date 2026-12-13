package de.teamlapen.vampirism.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.teamlapen.lib.lib.util.BasicCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Phase 11H: STUBBED — setTitleGender() not yet ported to Fabric FactionPlayerHandler.
 * Argument structure preserved for auto-completion.
 */
public class GenderCommand extends BasicCommand {

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("title-gender")
                .then(Commands.argument("female", BoolArgumentType.bool())
                        .executes(ctx -> setGender(ctx, ctx.getSource().getPlayerOrException(),
                                BoolArgumentType.getBool(ctx, "female"))));
    }

    @SuppressWarnings("SameReturnValue")
    private static int setGender(@NotNull CommandContext<CommandSourceStack> ctx,
                                 @NotNull Player player, boolean female) {
        // STUB: setTitleGender() not yet ported to Fabric FactionPlayerHandler
        ctx.getSource().sendFailure(Component.literal("[Vampirism] title-gender: not implemented yet"));
        return 1;
    }
}
