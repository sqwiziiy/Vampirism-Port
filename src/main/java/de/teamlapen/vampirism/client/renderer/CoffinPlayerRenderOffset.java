package de.teamlapen.vampirism.client.renderer;

/**
 * Pure policy for placing an upright sleeping player model inside a vertical coffin.
 *
 * <p>The correction is along the coffin's vertical longitudinal axis. A horizontal
 * facing rotates around that same axis, so the local Y correction remains identical
 * for all four cardinal facings.
 */
public final class CoffinPlayerRenderOffset {

    private static final Offset ZERO = new Offset(0.0, 0.0, 0.0);
    // With the retained 0.95 vertical scale, -0.80 keeps the 1.8-block model
    // within the two-block coffin envelope, including a small upper clearance.
    private static final Offset VERTICAL_COFFIN = new Offset(0.0, -0.80, 0.0);

    private CoffinPlayerRenderOffset() {
    }

    public static Offset forSleepingPlayer(
            boolean player,
            boolean sleeping,
            boolean spectator,
            boolean standingPose,
            boolean coffin,
            boolean verticalCoffin,
            String horizontalFacing
    ) {
        if (!player || !sleeping || spectator || !standingPose || !coffin || !verticalCoffin
                || horizontalFacing == null) {
            return ZERO;
        }
        return switch (horizontalFacing) {
            case "north", "east", "south", "west" -> VERTICAL_COFFIN;
            default -> ZERO;
        };
    }

    public record Offset(double x, double y, double z) {
    }
}
