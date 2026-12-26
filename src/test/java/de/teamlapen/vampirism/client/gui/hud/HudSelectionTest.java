package de.teamlapen.vampirism.client.gui.hud;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import com.google.gson.JsonParser;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HudSelectionTest {
    private static final int W=220, H=158;
    private static final EnumSet<HudElement> PAIR = EnumSet.of(HudElement.LEVEL, HudElement.TARGET_BLOOD);
    private static final Map<HudElement, HudLayout.Box> NATURAL = Map.of(
            HudElement.LEVEL, new HudLayout.Box(20, 20, 14, 8),
            HudElement.TARGET_BLOOD, new HudLayout.Box(60, 40, 20, 8));


    private static HudLayout origin() {
        var layout = HudLayout.preset(HudLayout.Builtin.CLASSIC);
        var level = new HudLayout.Placement(HudLayout.Anchor.TOP_LEFT, 20, 20, 150, true, false);
        var target = new HudLayout.Placement(HudLayout.Anchor.BOTTOM_RIGHT, 0, 0, 50, false, false);
        target = HudLayout.placeAt(target,target.anchor(),W,H,NATURAL.get(HudElement.TARGET_BLOOD),60,40,false);
        return layout.with(HudElement.LEVEL,level).with(HudElement.TARGET_BLOOD,target);
    }

    private static HudLayout.Box box(HudLayout l, HudElement e) {
        return HudLayout.resolve(l.get(e),W,H,NATURAL.get(e));
    }

    private static void movedExactly(HudLayout start, HudLayout end, int dx, int dy) {
        for (HudElement element : PAIR) {
            var a=box(start,element); var b=box(end,element);
            assertEquals(a.x()+dx,b.x()); assertEquals(a.y()+dy,b.y());
            assertEquals(a.w(),b.w()); assertEquals(a.h(),b.h());
            assertEquals(start.get(element).anchor(), end.get(element).anchor());
            assertEquals(start.get(element).scale(), end.get(element).scale());
            assertEquals(start.get(element).visible(), end.get(element).visible());
        }
        for (HudElement e : HudElement.values()) if (!PAIR.contains(e)) assertEquals(start.get(e),end.get(e));
    }

    @Test void marqueeIntersectsOnlyPositiveAreaAndWorksInEveryDirection() {
        for (double[] points : new double[][]{{10,10,71,49},{71,49,10,10},{10,49,71,10},{71,10,10,49},{-50,-50,71,49}})
            assertEquals(PAIR,HudSelection.hits(HudSelection.Rectangle.between(points[0],points[1],points[2],points[3],W,H),NATURAL));
        assertEquals(EnumSet.of(HudElement.LEVEL),HudSelection.hits(HudSelection.Rectangle.between(20,20,60,28,W,H),NATURAL));
        assertTrue(HudSelection.hits(HudSelection.Rectangle.between(20,20,20,20,W,H),NATURAL).isEmpty());
        assertTrue(HudSelection.hits(HudSelection.Rectangle.between(-5,-5,-2,-2,W,H),NATURAL).isEmpty());
    }

    @Test void mixedAnchorsAndHiddenElementMoveAsOneWithoutScaleOrVisibilityEdits() {
        var base=origin();
        var result=HudSelection.translate(base,PAIR,NATURAL,W,H,7,9,false);
        assertFalse(result.blocked()); movedExactly(base,result.layout(),7,9);
        assertFalse(result.layout().get(HudElement.TARGET_BLOOD).visible());
        assertSame(base,HudSelection.translate(base,PAIR,NATURAL,W,H,0,0,false).layout());
    }

    @Test void unionClampingAndCenterOrEdgeSnapNeverDistortSpacing() {
        var base=origin();
        // Union x20..70, y20..44. Centered left/top are (85,67).
        movedExactly(base,HudSelection.translate(base,PAIR,NATURAL,W,H,-18,-17,true).layout(),-20,-20);
        movedExactly(base,HudSelection.translate(base,PAIR,NATURAL,W,H,63,45,true).layout(),65,47);
        movedExactly(base,HudSelection.translate(base,PAIR,NATURAL,W,H,-900,900,false).layout(),-20,114);
        movedExactly(base,HudSelection.translate(base,PAIR,NATURAL,W,H,63,45,false).layout(),63,45);
    }

    @Test void everySelectionLabelIsTranslatedAndCountPlaceholdersAreValid() throws Exception {
        String prefix="gui.vampirism.hud_editor.";
        for(String locale:List.of("en_us","ru_ru")) {
            var json=JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/vampirism/lang",locale+".json"))).getAsJsonObject();
            for(String suffix:List.of("selection_none","selection_count","selection_move",
                    "selection_adjust","marquee_hint","selection_blocked")) {
                String key=prefix+suffix;
                assertTrue(json.has(key),locale+" missing "+key);
                String label=json.get(key).getAsString();
                assertFalse(label.isBlank());
                assertNotEquals(key,label);
                long placeholders=label.chars().filter(c->c=='%').count();
                if(suffix.equals("selection_count") || suffix.equals("selection_move")) {
                    assertEquals(1,placeholders);
                    assertTrue(label.contains("%s"));
                    assertTrue(String.format(Locale.ROOT,label,3).contains("3"));
                } else assertEquals(0,placeholders);
            }
        }
    }

    @Test void oversizedLegacyUnionCannotBeMovedByIndividuallyClampingItsMembers() {
        var base=HudLayout.preset(HudLayout.Builtin.CLASSIC);
        var far=Map.of(HudElement.LEVEL,new HudLayout.Box(-250,0,14,8),
                HudElement.TARGET_BLOOD,new HudLayout.Box(205,20,10,8));
        var result=HudSelection.translate(base,PAIR,far,W,H,5,8,true);
        assertTrue(result.blocked()); assertSame(base,result.layout());
        assertSame(base,HudSelection.translate(base,EnumSet.noneOf(HudElement.class),far,W,H,5,8,true).layout());
    }
}
