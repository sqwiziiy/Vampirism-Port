package de.teamlapen.vampirism.entity.vampire.action;

import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.vampire.IVampire;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.PathfinderMob;
import org.jetbrains.annotations.NotNull;

/**
 * Vampire entity action: temporarily ignores sun damage by applying low-amplifier Sunscreen.
 * Fabric port of Forge IgnoreSunDamageEntityAction.
 *
 * <p>Uses SUNSCREEN amplifier 0 (minimal protection). On deactivate, only removes the effect
 * if the current amplifier is still 0 (to avoid removing a stronger Sunscreen applied elsewhere,
 * e.g. by SunscreenEntityAction which uses amplifier 3).
 *
 * <p>Weight is 0 at night or in rain, otherwise 3 if entity is taking sun damage, 1 otherwise.
 */
public class IgnoreSunDamageEntityAction<T extends PathfinderMob & IEntityActionUser> extends VampireEntityAction<T> implements ILastingAction<T> {

    public IgnoreSunDamageEntityAction(@NotNull EntityActionTier tier, EntityClassType... param) {
        super(tier, param);
    }

    @Override
    public void activate(@NotNull T entity) {
        entity.addEffect(new MobEffectInstance(ModEffects.SUNSCREEN.get(), getDuration(entity.getEntityLevel()), 0));
    }

    @Override
    public void deactivate(@NotNull T entity) {
        var existing = entity.getEffect(ModEffects.SUNSCREEN.get());
        if (existing != null && existing.getAmplifier() == 0) {
            entity.removeEffect(ModEffects.SUNSCREEN.get());
        }
    }

    @Override
    public int getCooldown(int level) {
        return VampirismConfig.BALANCE.eaIgnoreSundamageCooldown.get() * 20;
    }

    @Override
    public int getDuration(int level) {
        return VampirismConfig.BALANCE.eaIgnoreSundamageDuration.get() * 20;
    }

    @Override
    public int getWeight(@NotNull PathfinderMob entity) {
        if (!entity.getCommandSenderWorld().isDay() || entity.getCommandSenderWorld().isRaining()) {
            return 0;
        }
        return ((IVampire) entity).isGettingSundamage(entity.level()) ? 3 : 1;
    }

    @Override
    public void onUpdate(T entity, int duration) {
        // No per-tick logic; effect handles sun damage on its own.
    }
}
