package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;

public final class SpawnTestAnimalCommand {

    private SpawnTestAnimalCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("spawnTestAnimal")
                .requires(source -> source.hasPermission(3))
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Cow cow = EntityType.COW.create(player.level());
                    if (cow == null) {
                        context.getSource().sendFailure(Component.literal("Could not create test cow."));
                        return 0;
                    }
                    cow.setHealth(cow.getMaxHealth() / 4.2F);
                    cow.copyPosition(player);
                    player.level().addFreshEntity(cow);
                    return 0;
                });
    }
}
