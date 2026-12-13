package de.teamlapen.vampirism.entity.player.hunter.actions;

import de.teamlapen.vampirism.api.entity.player.actions.ILastingAction;
import de.teamlapen.vampirism.api.entity.player.hunter.DefaultHunterAction;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric port of Forge DisguiseHunterAction.
 */
public class DisguiseHunterAction extends DefaultHunterAction implements ILastingAction<IHunterPlayer> {
    private static final Logger LOGGER = LoggerFactory.getLogger(DisguiseHunterAction.class);
    private static final boolean ABILITY_DEBUG = Boolean.getBoolean("vampirism.abilityDebug");
    public static final int FADE_TICKS = 20;

    @Override
    protected boolean activate(@NotNull IHunterPlayer player, ActivationContext context) {
        ((HunterPlayer) player).getSpecialAttributes().activateDisguise();
        logState(player, "activate");
        return true;
    }

    @Override
    public boolean canBeUsedBy(@NotNull IHunterPlayer player) {
        return HunterActions.AWARENESS_HUNTER == null || !player.getActionHandler().isActionActive(HunterActions.AWARENESS_HUNTER);
    }

    @Override
    public int getCooldown(IHunterPlayer player) {
        return 0;
    }

    @Override
    public int getDuration(IHunterPlayer player) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isEnabled() {
        return VampirismConfig.BALANCE.haDisguiseEnabled.get();
    }

    @Override
    public void onActivatedClient(@NotNull IHunterPlayer player) {
        ((HunterPlayer) player).getSpecialAttributes().activateDisguise();
        logState(player, "onActivatedClient");
    }

    @Override
    public void onDeactivated(@NotNull IHunterPlayer player) {
        ((HunterPlayer) player).getSpecialAttributes().resetDisguise();
        logState(player, "onDeactivated");
    }

    @Override
    public void onReActivated(@NotNull IHunterPlayer player) {
        ((HunterPlayer) player).getSpecialAttributes().activateDisguise();
        logState(player, "onReActivated");
    }

    @Override
    public boolean onUpdate(@NotNull IHunterPlayer player) {
        ((HunterPlayer) player).getSpecialAttributes().increaseDisguiseTicks();
        logState(player, "onUpdate");
        return false;
    }

    @Override
    public boolean showHudDuration(Player player) {
        return true;
    }

    private void logState(@NotNull IHunterPlayer player, @NotNull String event) {
        if (!ABILITY_DEBUG) {
            return;
        }
        HunterPlayer hunter = (HunterPlayer) player;
        boolean active = HunterActions.DISGUISE_HUNTER != null && player.getActionHandler().isActionActive(HunterActions.DISGUISE_HUNTER);
        LOGGER.info("[VAMPIRISM ABILITY DEBUG] disguise_action_state side={} event={} active={} duration={}",
                player.isRemote() ? "client" : "server", event, active, getDuration(player));
        LOGGER.info("[VAMPIRISM ABILITY DEBUG] disguise_special_attr_update side={} disguised={} progress={}",
                player.isRemote() ? "client" : "server", hunter.getSpecialAttributes().isDisguised(), hunter.getSpecialAttributes().getDisguiseProgress());
    }
}
