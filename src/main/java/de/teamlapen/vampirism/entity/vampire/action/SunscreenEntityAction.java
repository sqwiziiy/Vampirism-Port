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
 * Vampire entity action: applies Sunscreen effect (amplifier 3) for full sun protection.
 * Fabric port of Forge SunscreenEntityAction.
 *
 * <p>Adds SUNSCREEN amplifier 3 on activate, removes it on deactivate.
 * Weight is 3 if entity is actively taking sun damage, 1 otherwise, 0 at night or in rain.
 */
public class SunscreenEntityAction<T extends PathfinderMob & IEntityActionUser> extends VampireEntityAction<T> implements ILastingAction<T> {

    public SunscreenEntityAction(@NotNull EntityActionTier tier, EntityClassType... param) {
        super(tier, param);
    }

    @Override
    public void activate(@NotNull T entity) {
        entity.getRepresentingEntity().addEffect(
                new MobEffectInstance(ModEffects.SUNSCREEN.get(), getDuration(entity.getEntityLevel()), 3, false, false));
    }

    @Override
    public void deactivate(@NotNull T entity) {
        entity.getRepresentingEntity().removeEffect(ModEffects.SUNSCREEN.get());
    }

    @Override
    public int getCooldown(int level) {
        return VampirismConfig.BALANCE.eaSunscreenCooldown.get() * 20;
    }

    @Override
    public int getDuration(int level) {
        return VampirismConfig.BALANCE.eaSunscreenDuration.get() * 20;
    }

    @Override
    public int getWeight(@NotNull PathfinderMob entity) {
        if (!entity.getCommandSenderWorld().isDay() || entity.getCommandSenderWorld().isRaining()) {
            return 0;
        }
        return ((IVampire) entity).isGettingSundamage(entity.getCommandSenderWorld()) ? 3 : 1;
    }

    @Override
    public void onUpdate(T entity, int duration) {
        // Sunscreen effect handles itself; no per-tick logic needed.
    }
}
