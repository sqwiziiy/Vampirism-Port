package de.teamlapen.vampirism.mixin;

import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.effects.VampirismPotion;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(AreaEffectCloud.class)
public abstract class AreaEffectCloudHunterPotionMixin extends Entity {

    @Unique
    private LivingEntity vampirism$currentCloudTarget;

    protected AreaEffectCloudHunterPotionMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Shadow
    public abstract Potion getPotion();

    @ModifyVariable(
            method = "tick()V",
            at = @At(value = "STORE"),
            index = 7
    )
    private LivingEntity vampirism$captureCloudTarget(LivingEntity target) {
        this.vampirism$currentCloudTarget = target;
        return target;
    }

    @ModifyVariable(
            method = "tick()V",
            at = @At(value = "STORE"),
            index = 15
    )
    private MobEffectInstance vampirism$replaceHunterCloudEffectForVampireTarget(MobEffectInstance effect) {
        if (!Helper.isVampire(this.vampirism$currentCloudTarget)) {
            return effect;
        }
        if (!(this.getPotion() instanceof VampirismPotion.HunterPotion)) {
            return effect;
        }
        return new MobEffectInstance(ModEffects.POISON.get(), 60, 1);
    }
}
