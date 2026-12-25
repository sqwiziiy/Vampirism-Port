package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.util.TotemHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe an accepted player bell hit without replacing vanilla's bell/raid behaviour. */
@Mixin(BellBlock.class)
public class BellBlockRaidMixin {
    @Inject(method = "onHit", at = @At("RETURN"))
    private void vampirism$ringVillageRaidBell(Level level, BlockState state, BlockHitResult hit,
                                               @Nullable Player player, boolean checkHit,
                                               CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && player != null && level instanceof ServerLevel serverLevel) {
            TotemHelper.ringBell(serverLevel, hit.getBlockPos(), player);
        }
    }
}
