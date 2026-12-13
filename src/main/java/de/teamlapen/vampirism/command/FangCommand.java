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

public class FangCommand extends BasicCommand {

    private static final int FANG_TYPE_COUNT = 7;

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("fang")
                .then(Commands.argument("type", IntegerArgumentType.integer(0, FANG_TYPE_COUNT - 1))
                        .executes(ctx -> setFang(ctx, ctx.getSource().getPlayerOrException(),
                                IntegerArgumentType.getInteger(ctx, "type"))));
    }

    private static int setFang(@NotNull CommandContext<CommandSourceStack> ctx,
                                @NotNull Player player, int type) {
        VampirePlayer.getOpt(player).ifPresent(v -> v.setFangType(type));
        ctx.getSource().sendSuccess(() -> Component.translatable("command.vampirism.base.fang.success", type), false);
        return type;
    }
}
