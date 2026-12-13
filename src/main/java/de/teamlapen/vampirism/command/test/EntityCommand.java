package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;

/** Bounded, read-only report of nearby entities, matching the Forge test helper. */
public final class EntityCommand {

    private EntityCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("entity")
                .requires(source -> source.hasPermission(0))
                .executes(context -> inspect(context.getSource(), context.getSource().getPlayerOrException()));
    }

    private static int inspect(CommandSourceStack source, ServerPlayer player) {
        for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(3.0D, 2.0D, 3.0D))) {
            if (entity instanceof PathfinderMob) {
                source.sendSuccess(() -> Component.literal(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString()), true);
            } else {
                source.sendSuccess(() -> Component.literal("Not biteable " + entity.getClass().getName()), true);
            }
        }
        return 0;
    }
}
