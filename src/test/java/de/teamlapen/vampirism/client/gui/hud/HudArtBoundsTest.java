package de.teamlapen.vampirism.client.gui.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudArtBoundsTest {
    @Test void classicLevelOutlineAndTranslationsFollowLegacyOffsetsAndOriginalOddWidthRounding() {
        for(int w:new int[]{320,321,426,427,854}) for(int textWidth:new int[]{5,6,13,38}) {
            var b=HudArt.levelBounds(w,240,textWidth,9,7,48);
            assertEquals((w-textWidth)/2+6,b.x()); assertEquals(191,b.y());
            assertEquals(textWidth+2,b.w()); assertEquals(11,b.h());
            assertSame(b,HudArt.levelBounds(w,240,textWidth,9,7,48));
        }
    }

    @Test void bloodAndEitherFeedingGroupContainExactlyTheirVisuals() {
        var b=HudArt.bloodBounds(321,111);
        assertEquals(new HudLayout.Box(170,111,81,9),b);
        assertEquals(new HudLayout.Box(152,132,16,2),HudArt.progressBounds(321,240));
        var compact=HudArt.targetBounds(321,240,0,9,false);
        assertEquals(new HudLayout.Box(142,137,36,5),compact);
        var wide=HudArt.targetBounds(321,240,47,9,true);
        assertEquals(new HudLayout.Box(137,137,48,17),wide);
    }
    @Test void actionRowGrowsLeftAndIncludesOnlyTheActualHighlight() {
        assertEquals(new HudLayout.Box(294,180,20,20),HudArt.actionBounds(320,240,1,true));
        assertEquals(new HudLayout.Box(256,180,58,20),HudArt.actionBounds(320,240,3,true));
        assertEquals(new HudLayout.Box(256,182,56,16),HudArt.actionBounds(320,240,3,false));
    }
    @Test void fittedFourteenActionRowDoesNotGainOnePixelFromFloatRounding() {
        var p=new HudLayout.Placement(HudLayout.Anchor.TOP_LEFT,0,0,120,true,false);
        var natural=HudArt.actionBounds(321,240,14,true);
        assertEquals(321,HudLayout.resolve(p,321,240,natural).w());
        var anchored=HudLayout.placeAt(p,HudLayout.Anchor.BOTTOM_RIGHT,321,240,natural,0,0,false);
        var resolved=HudLayout.resolve(anchored,321,240,natural);
        assertEquals(0,resolved.x()); assertEquals(321,resolved.w());
    }
}
