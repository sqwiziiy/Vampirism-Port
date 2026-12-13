package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Vampire hissing action - scares nearby mobs and makes them stop targeting the player.
 * Fabric port of Forge HissingAction.
 */
public class HissingAction extends DefaultVampireAction {
    private static final Logger LOGGER = LogManager.getLogger(HissingAction.class);
    private static final double RADIUS = 10.0D;
    private static final int FEAR_TICKS = 60;

    @Override
    public int getCooldown(IVampirePlayer player) {
        return VampirismConfig.BALANCE.vaHissingCooldown.get() * 20;
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.vaHissingEnabled.get();
    }

    @Override
    protected boolean activate(@NotNull IVampirePlayer vampire, ActivationContext context) {
        Player player = vampire.getRepresentingPlayer();
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ENTITY_VAMPIRE_SCREAM().get(), SoundSource.PLAYERS, 1, 1);
        if (!(player.level() instanceof ServerLevel level)) {
            return true;
        }

        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, new AABB(player.blockPosition()).inflate(RADIUS), mob -> canFearTarget(player, mob));
        for (Mob mob : mobs) {
            if (mob.getTarget() == player) {
                mob.targetSelector.getRunningGoals().filter(goal -> goal.getGoal() instanceof TargetGoal).forEach(WrappedGoal::stop);
                mob.setTarget(null);
            }
            VampireCrowdControlHandler.fear(mob, player, FEAR_TICKS);
        }

        LOGGER.info("Vampire Crowd Control: Affected {} entities in radius.", mobs.size());
        return true;
    }

    @Override
    public boolean showHudCooldown(Player player) {
        return true;
    }

    private boolean canFearTarget(@NotNull Player caster, @NotNull Mob target) {
        return target.isAlive() && VampirismAPI.factionRegistry().getFaction(target) != VReference.VAMPIRE_FACTION;
    }
}
