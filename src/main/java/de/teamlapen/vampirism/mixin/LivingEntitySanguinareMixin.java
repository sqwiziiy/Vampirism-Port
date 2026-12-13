package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.core.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntitySanguinareMixin {

    @Inject(method = "onEffectRemoved(Lnet/minecraft/world/effect/MobEffectInstance;)V", at = @At("HEAD"))
    private void vampirism$convertOnSanguinareRemoval(MobEffectInstance effectInstance, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide || effectInstance == null || effectInstance.getEffect() != ModEffects.SANGUINARE.get() || !(self instanceof PathfinderMob mob)) {
            return;
        }
        if (self.isRemoved()) {
            return;
        }
        VampirismAPI.getExtendedCreatureVampirism(mob).ifPresent(creature -> creature.makeVampire());
    }

    @Inject(method = "die(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At("HEAD"))
    private void vampirism$convertOnSanguinareDeath(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide || !(self instanceof PathfinderMob mob) || !self.hasEffect(ModEffects.SANGUINARE.get())) {
            return;
        }
        VampirismAPI.getExtendedCreatureVampirism(mob).ifPresent(creature -> creature.makeVampire());
    }
}
