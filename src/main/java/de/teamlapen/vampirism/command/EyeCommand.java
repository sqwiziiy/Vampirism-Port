package de.teamlapen.vampirism.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

public class EyeCommand extends BasicCommand {

    private static final int EYE_TYPE_COUNT = 16;

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("eye")
                .then(Commands.argument("type", IntegerArgumentType.integer(0, EYE_TYPE_COUNT - 1))
                        .executes(ctx -> setEye(ctx, ctx.getSource().getPlayerOrException(),
                                IntegerArgumentType.getInteger(ctx, "type"))));
    }

    private static int setEye(@NotNull CommandContext<CommandSourceStack> ctx,
                               @NotNull Player player, int type) {
        VampirePlayer.getOpt(player).ifPresent(v -> v.setEyeType(type));
        ctx.getSource().sendSuccess(() -> Component.translatable("command.vampirism.base.eye.success", type), false);
        return type;
    }
}
