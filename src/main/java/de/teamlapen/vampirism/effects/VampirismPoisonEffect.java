package de.teamlapen.vampirism.effects;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

/**
 * Vampirism poison: deals damage per tick, killing at DEADLY_AMPLIFIER.
 * Fabric port of Forge VampirismPoisonEffect.
 *
 * <p>The Forge version calls DamageHandler.hurtVanilla() which is not yet ported.
 * We replace it with the vanilla entity.hurt(entity.damageSources().magic(), damage)
 * pattern which is safe to use in Fabric 1.20.1.
 * The deadly-amplifier kill behavior is preserved.
 */
public class VampirismPoisonEffect extends VampirismEffect {

    public static final int DEADLY_AMPLIFIER = 4;

    public VampirismPoisonEffect(int potionColor) {
        super(MobEffectCategory.HARMFUL, potionColor);
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
        float damage = amplifier >= DEADLY_AMPLIFIER
                ? amplifier
                : Math.min(entity.getHealth() - 1, Math.max(1, amplifier));
        if (damage > 0) {
            entity.hurt(entity.damageSources().magic(), damage);
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        int interval = 25 >> amplifier;
        if (interval > 0) {
            return duration % interval == 0;
        }
        return true;
    }
}
