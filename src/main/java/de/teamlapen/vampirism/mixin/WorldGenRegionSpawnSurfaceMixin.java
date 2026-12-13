package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.entity.SpawnSurfaceCancellation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the same insertion guard to chunk-generation and structure population. */
@Mixin(WorldGenRegion.class)
public abstract class WorldGenRegionSpawnSurfaceMixin {
    @Inject(method = "addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void vampirism$cancelSpawnSurfaceEntity(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof SpawnSurfaceCancellation cancellation
                && cancellation.vampirism$isSpawnSurfaceCancelled()) {
            cir.setReturnValue(false);
        }
    }
}
