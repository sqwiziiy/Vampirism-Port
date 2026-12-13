package de.teamlapen.vampirism.entity.player.vampire;

import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampireVision;
import de.teamlapen.vampirism.config.VampirismConfig;

/**
 * Blood vision state toggle.
 */
public class BloodVision implements IVampireVision {

    @Override
    public String getTranslationKey() {
        return "skill.vampirism.blood_vision";
    }

    @Override
    public void onActivated(IVampirePlayer player) {
        if (player instanceof VampirePlayer vampirePlayer) {
            vampirePlayer.getSpecialAttributes().blood_vision = true;
        }
    }

    @Override
    public void onDeactivated(IVampirePlayer player) {
        if (player instanceof VampirePlayer vampirePlayer) {
            vampirePlayer.getSpecialAttributes().blood_vision = false;
        }
    }

    @Override
    public void tick(IVampirePlayer player) {
    }

    @Override
    public boolean isEnabled() {
        return !VampirismConfig.BALANCE.vpBloodVisionDisabled.get();
    }
}
