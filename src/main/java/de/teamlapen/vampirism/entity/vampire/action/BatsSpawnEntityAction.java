package de.teamlapen.vampirism.entity.vampire.action;

import de.teamlapen.vampirism.api.entity.EntityClassType;
import de.teamlapen.vampirism.api.entity.actions.EntityActionTier;
import de.teamlapen.vampirism.api.entity.actions.IEntityActionUser;
import de.teamlapen.vampirism.api.entity.actions.IInstantAction;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.entity.BlindingBatEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.PathfinderMob;
import org.jetbrains.annotations.NotNull;

/**
 * Real server-side port of Forge BatsSpawnEntityAction.
 * Spawns a temporary swarm of blinding bats around the acting vampire entity.
 */
public class BatsSpawnEntityAction<T extends PathfinderMob & IEntityActionUser> extends VampireEntityAction<T> implements IInstantAction<T> {

    public BatsSpawnEntityAction(@NotNull EntityActionTier tier, EntityClassType... param) {
        super(tier, param);
    }

    @Override
    public boolean activate(@NotNull T entity) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }

        int amount = VampirismConfig.BALANCE.eaBatspawnAmount.get();
        for (int index = 0; index < amount; index++) {
            BlindingBatEntity bat = ModEntities.BLINDING_BAT.create(serverLevel);
            if (bat != null) {
                bat.restrictLiveSpan();
                bat.setResting(false);
                bat.copyPosition(entity);
                serverLevel.addFreshEntity(bat);
            }
        }

        serverLevel.playSound(null, entity.getX(), entity.getY(), entity.getZ(), ModSounds.BAT_SWARM(),
                SoundSource.PLAYERS, 1.3F, serverLevel.random.nextFloat() * 0.2F + 1.3F);
        return true;
    }

    @Override
    public int getCooldown(int level) {
        return VampirismConfig.BALANCE.eaBatspawnCooldown.get() * 20;
    }
}