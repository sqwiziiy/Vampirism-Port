package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.SpawnSurfaceCancellation;
import de.teamlapen.vampirism.world.SpawnSurfacePolicy;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Records the server-side Forge FinalizeSpawn cancellation before mob initialization. */
@Mixin(Mob.class)
public abstract class MobSpawnSurfaceMixin implements SpawnSurfaceCancellation {
    @Unique
    private boolean vampirism$spawnSurfaceCancelled;

    @Override
    public boolean vampirism$isSpawnSurfaceCancelled() {
        return vampirism$spawnSurfaceCancelled;
    }

    @Override
    public void vampirism$setSpawnSurfaceCancelled(boolean cancelled) {
        vampirism$spawnSurfaceCancelled = cancelled;
    }

    @Inject(method = "finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/MobSpawnType;Lnet/minecraft/world/entity/SpawnGroupData;Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/world/entity/SpawnGroupData;", at = @At("HEAD"))
    private void vampirism$checkSpawnSurface(ServerLevelAccessor level, DifficultyInstance difficulty,
                                              MobSpawnType reason, @Nullable SpawnGroupData spawnData,
                                              @Nullable CompoundTag spawnTag,
                                              CallbackInfoReturnable<SpawnGroupData> cir) {
        Mob mob = (Mob) (Object) this;
        if (SpawnSurfacePolicy.shouldCancel(mob, level)) {
            vampirism$setSpawnSurfaceCancelled(true);
        }
    }
}
