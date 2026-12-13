package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public final class HealCommand {

    private HealCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("heal")
                .requires(source -> source.hasPermission(2))
                .executes(context -> {
                    context.getSource().getPlayerOrException().heal(10_000.0F);
                    return 0;
                });
    }
}
