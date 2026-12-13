package de.teamlapen.vampirism.client;

import de.teamlapen.vampirism.client.gui.screens.skills.SkillTreeRenderLayout;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillTreeRenderLayoutTest {
    @Test
    void multiSkillNineSliceUsesSliceDimensionsBeforeSourceCoordinates() {
        assertEquals(new SkillTreeRenderLayout.NineSliceArguments(
                        40, 70, 62, 26, 3, 3, 3, 3, 26, 26, 200, 0),
                SkillTreeRenderLayout.MULTI_SKILL_NODE.at(40, 70, 62, 26));
    }

    @Test
    void tooltipNineSliceUsesTwoHundredByTwentyRegionAtZeroEightyOne() {
        assertEquals(new SkillTreeRenderLayout.NineSliceArguments(
                        12, 22, 145, 55, 3, 3, 3, 3, 200, 20, 0, 81),
                SkillTreeRenderLayout.TOOLTIP_PANEL.at(12, 22, 145, 55));
    }

    @Test
    void headerKeepsFullLabelWhenItFits() {
        assertEquals(new SkillTreeRenderLayout.HeaderPlan(SkillTreeRenderLayout.PointsPresentation.FULL, 80),
                SkillTreeRenderLayout.headerPlan(80, 90, 50, 20, 190, 8));
    }

    @Test
    void headerUsesCompactLabelWithoutClippingPointsValue() {
        assertEquals(new SkillTreeRenderLayout.HeaderPlan(SkillTreeRenderLayout.PointsPresentation.COMPACT, 80),
                SkillTreeRenderLayout.headerPlan(80, 110, 50, 20, 140, 8));
    }

    @Test
    void headerShortensTitleOnlyAfterCompactLabelCannotFitBesideIt() {
        assertEquals(new SkillTreeRenderLayout.HeaderPlan(SkillTreeRenderLayout.PointsPresentation.COMPACT, 52),
                SkillTreeRenderLayout.headerPlan(80, 130, 80, 20, 140, 8));
    }

    @Test
    void headerCanFallBackToTheEntireNumericValue() {
        assertEquals(new SkillTreeRenderLayout.HeaderPlan(SkillTreeRenderLayout.PointsPresentation.VALUE_ONLY, 42),
                SkillTreeRenderLayout.headerPlan(80, 150, 100, 20, 70, 8));
    }
}
