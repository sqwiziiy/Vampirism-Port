package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.util.EvasionOilDamageHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Places Evasion Oil at the server health-damage gate after absorption accounting. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityEvasionOilMixin {
    @Inject(
            method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(value = "JUMP", opcode = Opcodes.IFNE, ordinal = 0),
            cancellable = true
    )
    private void vampirism$applyEvasionOilAfterAbsorption(DamageSource source, float amount, CallbackInfo ci) {
        if (EvasionOilDamageHandler.tryEvade((LivingEntity) (Object) this, source)) {
            ci.cancel();
        }
    }
}
