package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class BiomeCommand {

    private BiomeCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("biome")
                .requires(source -> source.hasPermission(0))
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    String biomeId = player.level().registryAccess().registryOrThrow(Registries.BIOME)
                            .getKey(player.level().getBiome(player.blockPosition()).value()).toString();
                    context.getSource().sendSuccess(() -> Component.literal(biomeId), true);
                    return 0;
                });
    }
}
