package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.command.arguments.FactionArgument;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

public final class GiveBannerCommand {

    private GiveBannerCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("banner")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("faction", FactionArgument.factions())
                        .executes(context -> {
                            IFaction<?> faction = FactionArgument.getFaction(context, "faction");
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            player.addItem(faction.getVillageData().getBanner());
                            return 0;
                        }));
    }
}
