package de.teamlapen.vampirism.entity.hunter.action;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.actions.ILastingAction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Hunter entity action: periodically applies Garlic debuff to nearby vampire-faction players.
 * Fabric port of Forge GarlicAOFEntityAction.
 *
 * <p>Scans a 8×4×8 box around the hunter each tick during the action's duration.
 * Any vampire-faction player without Garlic (or with < 3 seconds remaining) gets the effect
 * applied for 99 ticks (≈5 seconds). Activate/deactivate are no-ops; all logic is in onUpdate.
 */
public class GarlicAOFEntityAction<T extends PathfinderMob & IEntityActionUser> extends HunterEntityAction<T> implements ILastingAction<T> {

    public GarlicAOFEntityAction(@NotNull EntityActionTier tier, EntityClassType... param) {
        super(tier, param);
    }

    @Override
    public void activate(T entity) {
        // No setup needed; garlic pulses are delivered in onUpdate.
    }

    @Override
    public void deactivate(T entity) {
        // No cleanup needed; the Garlic effect expires on its own.
    }

    @Override
    public int getCooldown(int level) {
        return VampirismConfig.BALANCE.eaGarlicCooldown.get() * 20;
    }

    @Override
    public int getDuration(int level) {
        return VampirismConfig.BALANCE.eaGarlicDuration.get() * 20;
    }

    @Override
    public int getWeight(@NotNull PathfinderMob entity) {
        // Higher weight when enemy players are nearby.
        return 1;
    }

    @Override
    public void onUpdate(@NotNull T entity, int duration) {
        AABB box = new AABB(
                entity.getX() - 4, entity.getY() - 1, entity.getZ() - 4,
                entity.getX() + 4, entity.getY() + 3, entity.getZ() + 4);
        List<Player> players = entity.getCommandSenderWorld().getEntitiesOfClass(Player.class, box);
        for (Player player : players) {
            if (VampirismAPI.factionRegistry().getFaction(player) == VReference.VAMPIRE_FACTION) {
                var existing = player.getEffect(ModEffects.GARLIC.get());
                if (existing == null || existing.getDuration() <= 60) {
                    player.addEffect(new MobEffectInstance(ModEffects.GARLIC.get(), 99));
                }
            }
        }
    }
}
