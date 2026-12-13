package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.vampirism.api.EnumStrength;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.world.VampirismWorldComponent;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

public final class GarlicCheckCommand {

    private GarlicCheckCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("garlicCheck")
                .requires(source -> source.hasPermission(2))
                .executes(context -> check(context.getSource(), context.getSource().getPlayerOrException(), false))
                .then(Commands.argument("print", BoolArgumentType.bool())
                        .executes(context -> check(context.getSource(), context.getSource().getPlayerOrException(),
                                BoolArgumentType.getBool(context, "print"))));
    }

    private static int check(CommandSourceStack source, ServerPlayer player, boolean print) {
        EnumStrength strength = VampirismComponentKeys.VAMPIRISM_WORLD.get(player.level())
                .getStrengthAtChunk(new ChunkPos(player.blockPosition()));
        source.sendSuccess(() -> Component.translatable(
                "command.vampirism.test.garliccheck.strength", strength), true);
        if (print && VampirismComponentKeys.VAMPIRISM_WORLD.get(player.level())
                instanceof VampirismWorldComponent component) {
            component.printDebug(source);
        }
        return 0;
    }
}
