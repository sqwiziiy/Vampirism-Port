package de.teamlapen.vampirism.client.renderer;

import java.util.OptionalDouble;

/** Pure policy and coordinate math for the first-person vertical-coffin camera. */
public final class CoffinCameraAlignment {

    public static final double PLAYER_MODEL_Y_SCALE = 0.95;
    public static final double VANILLA_SLEEP_CAMERA_RAISE = 0.30;

    private CoffinCameraAlignment() {
    }

    /**
     * Returns the per-setup camera Y correction, relative to vanilla Camera.setup's
     * sleeping position, so the camera eye follows the scaled and translated F28 model.
     */
    public static OptionalDouble yCorrection(
            Context context,
            double interpolatedEyeHeight,
            double modelLocalYOffset
    ) {
        if (!isEligible(context) || !Double.isFinite(interpolatedEyeHeight)
                || !Double.isFinite(modelLocalYOffset)) {
            return OptionalDouble.empty();
        }

        double renderedModelEyeY = PLAYER_MODEL_Y_SCALE * (interpolatedEyeHeight + modelLocalYOffset);
        double vanillaCameraEyeY = interpolatedEyeHeight + VANILLA_SLEEP_CAMERA_RAISE;
        return OptionalDouble.of(renderedModelEyeY - vanillaCameraEyeY);
    }

    private static boolean isEligible(Context context) {
        return context != null
                && context.localPlayer()
                && context.firstPerson()
                && context.sleeping()
                && context.standingPose()
                && !context.spectator()
                && context.sleepingPosPresent()
                && context.bothCoffinHalvesValid()
                && context.verticalCoffin()
                && isHorizontalFacing(context.horizontalFacing());
    }

    private static boolean isHorizontalFacing(String facing) {
        return "north".equals(facing)
                || "east".equals(facing)
                || "south".equals(facing)
                || "west".equals(facing);
    }

    public record Context(
            boolean localPlayer,
            boolean firstPerson,
            boolean sleeping,
            boolean standingPose,
            boolean spectator,
            boolean sleepingPosPresent,
            boolean bothCoffinHalvesValid,
            boolean verticalCoffin,
            String horizontalFacing
    ) {
    }
}
