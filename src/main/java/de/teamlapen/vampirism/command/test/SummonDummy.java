package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.lib.lib.util.BasicCommand;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.VampirismEntity;
import de.teamlapen.vampirism.entity.hunter.TrainingDummyHunterEntity;
import de.teamlapen.vampirism.entity.vampire.TrainingDummyVampireEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

public class SummonDummy extends BasicCommand {
    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("summonDummy")
                .requires(context -> context.hasPermission(PERMISSION_LEVEL_ADMIN))
                .then(Commands.literal("vampire").executes(context -> summon(context.getSource().getPlayerOrException(), true)))
                .then(Commands.literal("hunter").executes(context -> summon(context.getSource().getPlayerOrException(), false)));
    }

    private static int summon(@NotNull ServerPlayer player, boolean vampire) {
        VampirismEntity dummy = vampire
                ? new TrainingDummyVampireEntity(ModEntities.VAMPIRE, player.level())
                : new TrainingDummyHunterEntity(ModEntities.HUNTER, player.level());
        dummy.copyPosition(player);
        player.level().addFreshEntity(dummy);
        return 0;
    }
}
