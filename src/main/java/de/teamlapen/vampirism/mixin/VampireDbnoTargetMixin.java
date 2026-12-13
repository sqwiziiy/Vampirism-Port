package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.api.entity.hunter.IHunterMob;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mirrors Forge's combat TargetingConditions exclusion for non-Hunter mobs. */
@Mixin(TargetingConditions.class)
public abstract class VampireDbnoTargetMixin {

    @Shadow @Final private boolean isCombat;

    @Inject(method = "test(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("RETURN"), cancellable = true)
    private void vampirism$excludeDownedVampire(LivingEntity attacker, LivingEntity target,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && isCombat && target instanceof Player player && !(attacker instanceof IHunterMob)
                && VampirePlayer.getOpt(player).map(VampirePlayer::isDBNO).orElse(false)) {
            cir.setReturnValue(false);
        }
    }
}
