package de.teamlapen.vampirism.entity.player.vampire.actions;

import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.player.vampire.DefaultVampireAction;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Fabric port of Forge DisguiseVampireAction.
 */
public class DisguiseVampireAction extends DefaultVampireAction implements ILastingAction<IVampirePlayer> {

    @Override
    protected boolean activate(@NotNull IVampirePlayer player, ActivationContext context) {
        activate(player);
        return true;
    }

    protected void activate(@NotNull IVampirePlayer player) {
        VampirePlayer vampire = (VampirePlayer) player;
        vampire.setDisguiseActive(true);
    }

    @Override
    public int getCooldown(IVampirePlayer player) {
        return VampirismConfig.BALANCE.vaDisguiseCooldown.get() * 20;
    }

    @Override
    public boolean permitsZeroCooldown(IVampirePlayer player) {
        return true;
    }

    @Override
    public int getDuration(IVampirePlayer player) {
        return VampirismConfig.BALANCE.vaDisguiseDuration.get() * 20;
    }

    @Override
    public boolean hasInfiniteDuration(IVampirePlayer player) {
        return VampirismConfig.BALANCE.vaDisguiseInfinite.get();
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.vaDisguiseEnabled.get();
    }

    @Override
    public void onActivatedClient(@NotNull IVampirePlayer player) {
        activate(player);
    }

    @Override
    public void onDeactivated(@NotNull IVampirePlayer player) {
        VampirePlayer vampire = (VampirePlayer) player;
        vampire.setDisguiseActive(false);
    }

    @Override
    public void onReActivated(@NotNull IVampirePlayer player) {
        activate(player);
    }

    @Override
    public boolean onUpdate(IVampirePlayer player) {
        return false;
    }

    @Override
    public boolean showHudCooldown(Player player) {
        return true;
    }

    @Override
    public boolean showHudDuration(Player player) {
        return true;
    }
}
