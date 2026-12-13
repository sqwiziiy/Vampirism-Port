package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.lib.VampLib;
import de.teamlapen.lib.network.ClientboundUpdateEntityPacket;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/** Resends the executing player's existing Vampirism components to their client. */
public final class ForcePlayerSyncCommand {

    private ForcePlayerSyncCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("forcePlayerSync")
                .requires(source -> source.hasPermission(0))
                .executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    ClientboundUpdateEntityPacket update = ClientboundUpdateEntityPacket.createJoinWorldPacket(player);
                    if (update != null) {
                        update.markAsPlayerItself();
                        VampLib.dispatcher.sendTo(update, player);
                    }
                    return 0;
                });
    }
}
