package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import de.teamlapen.vampirism.entity.hunter.AggressiveVillagerEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;

public final class MakeVillagerAggressiveCommand {

    private MakeVillagerAggressiveCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("makeVillagerAgressive")
                .requires(source -> source.hasPermission(3))
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    for (Villager villager : player.getCommandSenderWorld().getEntitiesOfClass(
                            Villager.class, player.getBoundingBox().inflate(3, 2, 3))) {
                        if (villager instanceof IFactionEntity) {
                            continue;
                        }
                        UtilLib.replaceEntity(villager, AggressiveVillagerEntity.makeHunter(villager));
                    }
                    return 0;
                });
    }
}
