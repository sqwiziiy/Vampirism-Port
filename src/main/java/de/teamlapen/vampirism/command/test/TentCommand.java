package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.lib.lib.util.UtilLib;
import de.teamlapen.vampirism.blockentity.TentBlockEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class TentCommand {

    private TentCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("tent")
                .requires(source -> source.hasPermission(2))
                .executes(context -> configure(context.getSource(), context.getSource().getPlayerOrException(), false))
                .then(Commands.literal("advanced")
                        .executes(context -> configure(context.getSource(),
                                context.getSource().getPlayerOrException(), true)));
    }

    private static int configure(CommandSourceStack source, ServerPlayer player, boolean advanced) {
        HitResult hit = UtilLib.getPlayerLookingSpot(player, 5.0D);
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockEntity blockEntity = player.level().getBlockEntity(((BlockHitResult) hit).getBlockPos());
            if (blockEntity instanceof TentBlockEntity tent) {
                tent.setSpawn(true);
                if (advanced) {
                    tent.setAdvanced(true);
                }
                source.sendSuccess(() -> Component.translatable("command.vampirism.test.tent.success"), false);
            }
        }
        return 0;
    }
}
