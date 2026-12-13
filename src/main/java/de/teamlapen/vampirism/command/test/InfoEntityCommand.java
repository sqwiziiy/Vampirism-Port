package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.vampirism.VampirismModFabric;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class InfoEntityCommand {

    private InfoEntityCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("printEntityNBT")
                .requires(source -> source.hasPermission(3))
                .executes(context -> inspect(context.getSource(), context.getSource().getPlayerOrException()));
    }

    private static int inspect(CommandSourceStack source, ServerPlayer player) {
        for (Entity entity : player.getCommandSenderWorld().getEntities(
                player, player.getBoundingBox().inflate(3.0D, 2.0D, 3.0D))) {
            CompoundTag tag = new CompoundTag();
            entity.saveAsPassenger(tag);
            VampirismModFabric.LOGGER.info("Data {}", tag);
        }
        source.sendSuccess(() -> Component.translatable("command.vampirism.test.infoentity.printed"), false);
        return 0;
    }
}
