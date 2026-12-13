package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.blocks.CoffinBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityCoffinSleepPositionMixin {

    @Inject(method = "setPosToBed", at = @At("RETURN"))
    private void vampirism$setCoffinSleepPosition(BlockPos sleepingPos, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (!(entity instanceof Player player)) {
            return;
        }

        Level level = entity.level();
        BlockState state = level.getBlockState(sleepingPos);
        if (!(state.getBlock() instanceof CoffinBlock coffinBlock)) {
            return;
        }

        BlockPos headPos = sleepingPos;
        BlockState headState = state;
        if (headState.getValue(CoffinBlock.PART) != CoffinBlock.CoffinPart.HEAD) {
            headPos = coffinBlock.getOtherPos(sleepingPos, headState);
            headState = level.getBlockState(headPos);
        }
        if (headState.getBlock() instanceof CoffinBlock) {
            CoffinBlock.setCoffinSleepPosition(player, headPos, headState);
        }
    }
}
