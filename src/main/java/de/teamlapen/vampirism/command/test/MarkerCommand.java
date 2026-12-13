package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public final class MarkerCommand {

    private MarkerCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("marker")
                .requires(source -> source.hasPermission(3))
                .executes(context -> mark(null))
                .then(Commands.argument("args", StringArgumentType.greedyString())
                        .executes(context -> mark(StringArgumentType.getString(context, "args"))));
    }

    private static int mark(String args) {
        VampirismModFabric.LOGGER.debug("************************************************************");
        VampirismModFabric.LOGGER.debug("");
        VampirismModFabric.LOGGER.debug("Marker %s");
        if (args != null) {
            VampirismModFabric.LOGGER.debug(args);
        }
        VampirismModFabric.LOGGER.debug("");
        VampirismModFabric.LOGGER.debug("***********************************************************");
        return 0;
    }
}
