package de.teamlapen.vampirism.client.gui.screens.skills;

/** Geometry contracts for the Minecraft 1.20.1 skill-tree blit overloads. */
public final class SkillTreeRenderLayout {
    public static final NineSliceRegion MULTI_SKILL_NODE = new NineSliceRegion(26, 26, 200, 0, 3);
    public static final NineSliceRegion TOOLTIP_PANEL = new NineSliceRegion(200, 20, 0, 81, 3);

    private SkillTreeRenderLayout() {}

    /**
     * The full 1.20.1 GuiGraphics overload takes slice width/height before the source UV.
     * Keeping those named here avoids confusing them with the Forge blitWithBorder order.
     */
    public record NineSliceRegion(int sliceWidth, int sliceHeight, int u, int v, int border) {
        public NineSliceArguments at(int x, int y, int width, int height) {
            return new NineSliceArguments(x, y, width, height, border, border, border, border,
                    sliceWidth, sliceHeight, u, v);
        }
    }

    public record NineSliceArguments(
            int x, int y, int width, int height,
            int leftBorder, int topBorder, int rightBorder, int bottomBorder,
            int sliceWidth, int sliceHeight, int u, int v
    ) {}

    public enum PointsPresentation { FULL, COMPACT, VALUE_ONLY }

    public record HeaderPlan(PointsPresentation pointsPresentation, int titleMaxWidth) {}

    /** Keeps the entire points value visible, using a shorter translated label only when needed. */
    public static HeaderPlan headerPlan(
            int titleWidth,
            int fullPointsWidth,
            int compactPointsWidth,
            int valueWidth,
            int availableWidth,
            int gap
    ) {
        if (titleWidth + gap + fullPointsWidth <= availableWidth) {
            return new HeaderPlan(PointsPresentation.FULL, titleWidth);
        }
        if (compactPointsWidth + gap <= availableWidth) {
            return new HeaderPlan(PointsPresentation.COMPACT,
                    Math.min(titleWidth, availableWidth - gap - compactPointsWidth));
        }
        return new HeaderPlan(PointsPresentation.VALUE_ONLY,
                Math.min(titleWidth, Math.max(0, availableWidth - gap - valueWidth)));
    }
}
