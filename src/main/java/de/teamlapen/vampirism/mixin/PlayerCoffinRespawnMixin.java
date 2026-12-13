package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.blocks.CoffinRespawnPosition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(Player.class)
public abstract class PlayerCoffinRespawnMixin {

    @Inject(
            method = "findRespawnPositionAndUseSpawnBlock(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;FZZ)Ljava/util/Optional;",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void vampirism$useCoffinRespawnPosition(ServerLevel level, BlockPos savedPos, float angle,
                                                           boolean forced, boolean keepEverything,
                                                           CallbackInfoReturnable<Optional<Vec3>> cir) {
        Optional<Vec3> customPosition = CoffinRespawnPosition.forPlayerRespawn(level, savedPos, forced);
        if (customPosition.isPresent()) {
            cir.setReturnValue(customPosition);
        }
    }
}
