package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.effects.VampirismPotion;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ThrownPotion.class)
public abstract class ThrownPotionHunterPotionMixin extends ThrowableItemProjectile {

    @Unique
    private LivingEntity vampirism$currentSplashTarget;

    protected ThrownPotionHunterPotionMixin(EntityType<? extends ThrowableItemProjectile> entityType, Level level) {
        super(entityType, level);
    }

    @ModifyVariable(
            method = "applySplash(Ljava/util/List;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "STORE"),
            index = 7
    )
    private LivingEntity vampirism$captureSplashTarget(LivingEntity target) {
        this.vampirism$currentSplashTarget = target;
        return target;
    }

    @ModifyVariable(
            method = "applySplash(Ljava/util/List;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "STORE"),
            index = 13
    )
    private MobEffectInstance vampirism$replaceHunterPotionEffectForVampireTarget(MobEffectInstance effect) {
        if (!Helper.isVampire(this.vampirism$currentSplashTarget)) {
            return effect;
        }
        if (!(PotionUtils.getPotion(this.getItem()) instanceof VampirismPotion.HunterPotion)) {
            return effect;
        }
        return new MobEffectInstance(ModEffects.POISON.get(), 40, 1);
    }
}
