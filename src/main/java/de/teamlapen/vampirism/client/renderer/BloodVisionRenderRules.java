package de.teamlapen.vampirism.client.renderer;

/** Small, side-independent rules shared by the Blood Vision renderer and its tests. */
public final class BloodVisionRenderRules {
    public static final int BLOOD_COLOR = 0xFF0000;
    public static final int GARLIC_COLOR = 0x07FF07;
    public static final int UNKNOWN_COLOR = 0xA0A0A0;

    private BloodVisionRenderRules() {}

    public static int entityColor(boolean hasBlood, boolean poisonous, boolean hunter, boolean garlicSkill) {
        if (hasBlood && !poisonous) {
            return BLOOD_COLOR;
        }
        if (garlicSkill && (poisonous || hunter)) {
            return GARLIC_COLOR;
        }
        return UNKNOWN_COLOR;
    }

    public static boolean isWithinRange(double distanceSquared, double maximumDistanceSquared) {
        return distanceSquared <= maximumDistanceSquared;
    }

    public static int outlineAlpha(double distanceSquared, float progress) {
        double distanceAlpha = distanceSquared > 100.0 ? 50.0 : distanceSquared / 100.0 * 50.0;
        return (int) (distanceAlpha * Math.max(0.0F, Math.min(1.0F, progress)));
    }
}
