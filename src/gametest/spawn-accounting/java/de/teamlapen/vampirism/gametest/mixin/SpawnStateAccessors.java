package de.teamlapen.vampirism.gametest.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(NaturalSpawner.SpawnState.class)
public interface SpawnStateAccessors {
    @Invoker("canSpawnForCategory")
    boolean vampirism$canSpawnForCategory(MobCategory category, ChunkPos chunkPos);

    @Invoker("afterSpawn")
    void vampirism$afterSpawn(Mob mob, ChunkAccess chunk);
}
