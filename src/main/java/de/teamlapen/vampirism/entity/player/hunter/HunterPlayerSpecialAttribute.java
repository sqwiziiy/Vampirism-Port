package de.teamlapen.vampirism.entity.player.hunter;

import de.teamlapen.lib.util.ISoundReference;
import de.teamlapen.vampirism.api.items.IItemWithTier;
import de.teamlapen.vampirism.entity.player.hunter.actions.DisguiseHunterAction;
import org.jetbrains.annotations.Nullable;

/**
 * Stores special attributes that can be activated by skills or actions.
 * One attribute should only be modified by ONE skill/action.
 * 
 * Fabric port: Matches Forge HunterPlayerSpecialAttribute exactly.
 */
public class HunterPlayerSpecialAttribute {

    /**
     * Cached value for full hunter coat equipment.
     * Null if not fully equipped, otherwise min tier.
     * Updated by HunterPlayer#onServerTick from HunterCoatItem#isFullyEquipped.
     */
    @Nullable
    public IItemWithTier.TIER fullHunterCoat;
    private boolean disguised = false;
    private int disguiseTicks = 0;

    private double vampireDistanceRel = 0;
    /**
     * Set while blessing an item.
     */
    @Nullable
    public ISoundReference blessingSoundReference;

    public void activateDisguise() {
        disguised = true;
        disguiseTicks = 1;
    }

    public float getDisguiseProgress() {
        return disguiseTicks > DisguiseHunterAction.FADE_TICKS ? 1F : disguiseTicks / (float) DisguiseHunterAction.FADE_TICKS;
    }

    public float getVampireNearbyProgress() {
        return (float) vampireDistanceRel;
    }

    public void increaseDisguiseTicks() {
        disguiseTicks++;
    }

    public boolean isDisguised() {
        return disguised;
    }

    public boolean isVampireNearby() {
        return vampireDistanceRel > 0;
    }

    public void nearbyVampire(double distanceRel) {
        vampireDistanceRel = distanceRel;
    }

    public void clearVampireNearby() {
        vampireDistanceRel = 0;
    }

    public void resetDisguise() {
        disguiseTicks = 0;
        disguised = false;
    }
}
