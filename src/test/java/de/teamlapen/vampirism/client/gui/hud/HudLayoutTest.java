package de.teamlapen.vampirism.client.gui.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudLayoutTest {
    private static HudLayout.Placement at(HudLayout.Anchor a,int x,int y,int scale) {
        return new HudLayout.Placement(a,x,y,scale,true,false);
    }

    @Test void classicHonorsAllSuppliedLegacyCoordinatesIncludingNegativeConfiguredOffsets() {
        var box=new HudLayout.Box(-25,241,23,11);
        for (HudElement element:HudElement.values()) {
            var p=HudLayout.preset(HudLayout.Builtin.CLASSIC).get(element);
            assertTrue(p.visible()); assertTrue(p.classic()); assertEquals(100,p.scale());
            assertSame(box,HudLayout.resolve(p,320,240,box));
        }
    }

    @Test void nineAnchorsResolveScaledVisualEdgesAndCenterAcrossOddAndEvenViewports() {
        for(int w:new int[]{320,427,854,1189}) for(int h:new int[]{240,321,480}) {
            for(int width:new int[]{8,19,69}) for(int scale:new int[]{50,75,100,150,200}) {
                int i=0;
                for(var anchor:HudLayout.Anchor.values()) {
                    int ew=(width*scale+99)/100,eh=(11*scale+99)/100;
                    int[] x={0,(w-ew)/2,w-ew},y={0,(h-eh)/2,h-eh};
                    var box=HudLayout.resolve(at(anchor,0,0,scale),w,h,new HudLayout.Box(20,30,width,11));
                    assertEquals(new HudLayout.Box(x[i%3],y[i/3],ew,eh),box); i++;
                }
            }
        }
    }

    @Test void everyReanchorPreservesTheChosenVisualTopLeftAtFractionalScale() {
        var raw=new HudLayout.Box(17,21,31,9);
        for(var a:HudLayout.Anchor.values()) for(var b:HudLayout.Anchor.values()) {
            var p=at(a,4,-3,125); var first=HudLayout.resolve(p,317,211,raw);
            var next=HudLayout.placeAt(p,b,317,211,raw,first.x(),first.y(),false);
            assertFalse(next.classic()); assertEquals(first,HudLayout.resolve(next,317,211,raw));
        }
    }

    @Test void nearEdgesAndCentersSnapButFreeDragRemainsExact() {
        var natural=new HudLayout.Box(3,5,20,10); var p=at(HudLayout.Anchor.TOP_LEFT,0,0,100);
        for (int[] v:new int[][]{{2,3,0,0},{88,44,90,45},{179,88,180,90},{35,21,35,21}}) {
            var snapped=HudLayout.placeAt(p,p.anchor(),200,100,natural,v[0],v[1],true);
            assertEquals(v[2],snapped.x()); assertEquals(v[3],snapped.y());
            var free=HudLayout.placeAt(p,p.anchor(),200,100,natural,v[0],v[1],false);
            assertEquals(v[0],free.x()); assertEquals(v[1],free.y());
        }
    }

    @Test void resizingAndGrowingActionRowsStayReachable() {
        var p=at(HudLayout.Anchor.BOTTOM_RIGHT,900,-900,200);
        for(int width:new int[]{25,42,128,203,777}) {
            var box=HudLayout.resolve(p,320,200,new HudLayout.Box(9,8,width,16));
            assertTrue(box.x()>=0 && box.x()+box.w()<=320);
            assertTrue(box.y()>=0 && box.y()+box.h()<=200);
        }
    }

    @Test void independentlyMovableLevelAndPresetGroupsDontMutateClassic() {
        var layout=HudLayout.preset(HudLayout.Builtin.CLASSIC);
        var moved=layout.with(HudElement.LEVEL, at(HudLayout.Anchor.BOTTOM_CENTER,0,-64,100));
        assertEquals(176,HudLayout.resolve(moved.get(HudElement.LEVEL),320,251,new HudLayout.Box(146,204,21,11)).y());
        for(var e:HudElement.values()) if(e!=HudElement.LEVEL) assertEquals(layout.get(e),moved.get(e));
        assertEquals(layout,moved.reset(HudElement.LEVEL));
        for(var which:new HudLayout.Builtin[]{HudLayout.Builtin.LEFT_SIDE,HudLayout.Builtin.RIGHT_SIDE}) {
            var side=HudLayout.preset(which);
            int lastBottom=-1;
            for(var e:HudElement.values()) {
                var size=switch(e) {case LEVEL->new HudLayout.Box(0,0,20,11); case BLOOD->new HudLayout.Box(0,0,81,9);
                    case ACTIONS->new HudLayout.Box(0,0,100,20); case FEED_PROGRESS->new HudLayout.Box(0,0,16,2);
                    case TARGET_BLOOD->new HudLayout.Box(0,0,36,17);};
                var b=HudLayout.resolve(side.get(e),320,240,size);
                assertTrue(b.y()>lastBottom); lastBottom=b.y()+b.h()-1;
            }
        }
        var minimal=HudLayout.preset(HudLayout.Builtin.MINIMAL);
        for(var e:HudElement.values()) if(!e.hideable) assertTrue(minimal.get(e).visible());
        assertThrows(IllegalArgumentException.class,()->layout.with(HudElement.BLOOD,
                new HudLayout.Placement(HudLayout.Anchor.CENTER,0,0,100,false,false)));
    }

    @Test void invalidPlacementsAndHitTestBoundaries() {
        var b=new HudLayout.Box(5,9,13,14);
        assertTrue(b.contains(5,9)); assertTrue(b.contains(17.99,22.99));
        assertFalse(b.contains(18,9)); assertFalse(b.contains(5,23));
        for(int invalid:new int[]{Integer.MIN_VALUE,Integer.MAX_VALUE,65536}) {
            assertThrows(IllegalArgumentException.class,()->at(HudLayout.Anchor.TOP_LEFT,invalid,0,100));
        }
        assertThrows(IllegalArgumentException.class,()->at(HudLayout.Anchor.TOP_RIGHT,0,0,201));
        assertThrows(IllegalArgumentException.class,()->at(HudLayout.Anchor.TOP_RIGHT,0,0,49));
    }
}
