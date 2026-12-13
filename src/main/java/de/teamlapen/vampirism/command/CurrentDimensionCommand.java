package de.teamlapen.vampirism.command;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.teamlapen.lib.lib.util.BasicCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

public class CurrentDimensionCommand extends BasicCommand {

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("currentDimension")
                .requires(ctx -> ctx.hasPermission(PERMISSION_LEVEL_ALL))
                .executes(ctx -> currentDimension(ctx, ctx.getSource().getPlayerOrException()));
    }

    @SuppressWarnings("SameReturnValue")
    private static int currentDimension(@NotNull CommandContext<CommandSourceStack> ctx,
                                        @NotNull ServerPlayer player) {
        ctx.getSource().sendSuccess(() -> Component.translatable("command.vampirism.base.currentdimension.dimension",
                player.getCommandSenderWorld().dimension().location() + " ("
                + player.getServer().registryAccess()
                        .registryOrThrow(Registries.DIMENSION_TYPE)
                        .getKey(player.getCommandSenderWorld().dimensionType()) + ")"), false);
        return 0;
    }
}
