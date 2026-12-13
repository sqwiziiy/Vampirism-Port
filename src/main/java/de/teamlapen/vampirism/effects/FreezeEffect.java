package de.teamlapen.vampirism.effects;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

/**
 * Freeze effect: continually keeps the entity's frozen ticks at max.
 * Fabric port of Forge FreezeEffect.
 *
 * <p>Applies every tick (isDurationEffectTick returns true for all ticks).
 * Sets ticksFrozen to at least getTicksRequiredToFreeze() + 40 if the entity can freeze.
 */
public class FreezeEffect extends VampirismEffect {

    public FreezeEffect() {
        super(MobEffectCategory.HARMFUL, 0xFFFFFF);
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
        if (entity.canFreeze()) {
            entity.setTicksFrozen(Math.max(entity.getTicksRequiredToFreeze() + 40, entity.getTicksFrozen()));
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }
}
