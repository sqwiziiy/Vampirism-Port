package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.ModSounds;
import de.teamlapen.vampirism.entity.BlindingBatEntity;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Summon bat action - spawns blinding bats to attack enemies.
 * Fabric port of Forge SummonBatVampireAction.
 */
public class SummonBatVampireAction extends DefaultVampireAction {

    public SummonBatVampireAction() {
        super();
    }

    @Override
    public boolean activate(@NotNull IVampirePlayer player, ActivationContext context) {
        Player entityPlayer = player.getRepresentingPlayer();
        boolean refined = player.getSkillHandler().isRefinementEquipped(ModRefinements.SUMMON_BATS.get());
        int amount = VampirismConfig.BALANCE.vaSummonBatsAmount.get();
        if (amount > 1 && refined) {
            amount /= 2;
        }

        for (int i = 0; i < amount; i++) {
            BlindingBatEntity bat = ModEntities.BLINDING_BAT.create(entityPlayer.getCommandSenderWorld());
            if (bat != null) {
                bat.restrictLiveSpan();
                if (refined) {
                    bat.setTargeting();
                }
                bat.setResting(false);
                bat.copyPosition(entityPlayer);
                entityPlayer.getCommandSenderWorld().addFreshEntity(bat);
            }
        }
        entityPlayer.getCommandSenderWorld().playSound(
            null,
            entityPlayer.getX(),
            entityPlayer.getY(),
            entityPlayer.getZ(),
            ModSounds.BAT_SWARM,
            SoundSource.PLAYERS,
            1.3F,
            entityPlayer.getCommandSenderWorld().random.nextFloat() * 0.2F + 1.3F
        );
        return true;
    }

    @Override
    public boolean canBeUsedBy(@NotNull IVampirePlayer player) {
        return player.getActionHandler().isActionActive(VampireActions.BAT)
                || player.getSkillHandler().isRefinementEquipped(ModRefinements.SUMMON_BATS.get());
    }

    @Override
    public int getCooldown(@NotNull IVampirePlayer player) {
        double multiplier = player.getSkillHandler().isRefinementEquipped(ModRefinements.SUMMON_BATS.get()) ? 0.7D : 1.0D;
        return (int) (multiplier * VampirismConfig.BALANCE.vaSummonBatsCooldown.get() * 20);
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.vaSummonBatsEnabled.get();
    }

    @Override
    public boolean showHudCooldown(Player player) {
        return true;
    }
}
