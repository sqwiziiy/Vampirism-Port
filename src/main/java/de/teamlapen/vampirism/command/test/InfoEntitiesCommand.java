package de.teamlapen.vampirism.command.test;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.teamlapen.vampirism.api.VReference;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import it.unimi.dsi.fastutil.objects.Object2IntMap;

public final class InfoEntitiesCommand {

    private InfoEntitiesCommand() {
    }

    public static ArgumentBuilder<CommandSourceStack, ?> register() {
        return Commands.literal("info-entities")
                .requires(source -> source.hasPermission(3))
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    ServerLevel level = player.serverLevel();
                    NaturalSpawner.SpawnState spawnState = level.getChunkSource().getLastSpawnState();
                    if (spawnState == null) {
                        context.getSource().sendSuccess(() -> Component.literal("SpawnState unavailable; category counts have not been initialized."), true);
                        return 0;
                    }
                    Object2IntMap<MobCategory> counts = spawnState.getMobCategoryCounts();
                    context.getSource().sendSuccess(() -> Component.literal(String.format(
                            "Creature: %d (%d), Monster: %d (%d), Hunter: %d (%d), Vampire: %d (%d)",
                            counts.getOrDefault(MobCategory.CREATURE, 0), MobCategory.CREATURE.getMaxInstancesPerChunk(),
                            counts.getOrDefault(MobCategory.MONSTER, 0), MobCategory.MONSTER.getMaxInstancesPerChunk(),
                            counts.getOrDefault(VReference.HUNTER_CREATURE_TYPE, 0), VReference.HUNTER_CREATURE_TYPE.getMaxInstancesPerChunk(),
                            counts.getOrDefault(VReference.VAMPIRE_CREATURE_TYPE, 0), VReference.VAMPIRE_CREATURE_TYPE.getMaxInstancesPerChunk())), true);
                    return 0;
                });
    }
}
