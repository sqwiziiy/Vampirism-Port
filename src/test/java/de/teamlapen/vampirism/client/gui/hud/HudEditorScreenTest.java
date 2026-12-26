package de.teamlapen.vampirism.client.gui.hud;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises actual 1.20.1 Screen widgets with deterministic logical font metrics, not GL or a world. */
class HudEditorScreenTest {
    private static final String P = "gui.vampirism.hud_editor.";
    private static final Font FONT = new Font(id -> null, false) {
        @Override public int width(String text) { return text.length() * 6; }
        @Override public String plainSubstrByWidth(String text, int w) { return plainSubstrByWidth(text,w,false); }
        @Override public String plainSubstrByWidth(String text, int w, boolean backwards) {
            int length = Math.min(text.length(),Math.max(0,w)/6);
            return backwards ? text.substring(text.length()-length) : text.substring(0,length);
        }
    };
    private HudEditorScreen screen(int w, int h, HudConfig.Document doc) throws ReflectiveOperationException {
        var s = new HudEditorScreen(null, doc);
        Field font = Screen.class.getDeclaredField("font");
        font.setAccessible(true);
        font.set(s, FONT);
        s.width = w; s.height = h; s.init();
        return s;
    }
    private static Button button(HudEditorScreen s, String key) {
        return s.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.getMessage().getContents() instanceof TranslatableContents c &&
                        c.getKey().equals(P + key)).findFirst().orElseThrow(() -> new AssertionError(key));
    }
    private static void press(HudEditorScreen s, String key) { var b = button(s,key); assertTrue(b.active,key); b.onPress(); }
    private static List<EditBox> fields(HudEditorScreen s) {
        return s.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).toList();
    }
    private static HudConfig.Document draft(HudEditorScreen s) throws ReflectiveOperationException {
        Field f = HudEditorScreen.class.getDeclaredField("draft");
        f.setAccessible(true);
        return (HudConfig.Document) f.get(s);
    }
    private static void checkReachable(HudEditorScreen s) {
        var occupied = new ArrayList<AbstractWidget>();
        for (var c : s.children()) {
            var w = (AbstractWidget)c;
            assertTrue(w.getX() >= 0 && w.getY() >= 0 && w.getWidth()>0 && w.getHeight()>0);
            assertTrue(w.getX()+w.getWidth() <= s.width && w.getY()+w.getHeight() <= s.height);
            for (var o : occupied)
                assertFalse(w.getX() < o.getX()+o.getWidth() && w.getX()+w.getWidth() > o.getX()
                        && w.getY() < o.getY()+o.getHeight() && w.getY()+w.getHeight() > o.getY());
            occupied.add(w);
        }
    }

    @Test void allThreePagesKeepControlsReachableAtSmallAndWideSizes() throws Exception {
        for (int[] size : List.of(new int[]{220,158}, new int[]{320,240}, new int[]{427,240},
                new int[]{640,360}, new int[]{1280,720}, new int[]{1024,320})) {
            var s = screen(size[0],size[1],HudConfig.Document.defaults());
            checkReachable(s);
            press(s,"adjust"); checkReachable(s);
            press(s,"back_canvas"); press(s,"presets"); checkReachable(s);
        }
    }
    @Test void minimumCanvasKeepsElementNameAccessibleAndTinyFallbackCanCancel() throws Exception {
        var small = screen(220,158,HudConfig.Document.defaults());
        assertNotNull(button(small,"element.level").getTooltip());
        press(small,"element.level");
        assertNotNull(button(small,"element.blood").getTooltip());
        var tiny = screen(219,157,HudConfig.Document.defaults());
        assertEquals(1,tiny.children().size());
        var cancel = (Button)tiny.children().get(0);
        assertEquals("gui.cancel", ((TranslatableContents)cancel.getMessage().getContents()).getKey());
        checkReachable(tiny);
    }
    @Test void simulatedDragMovesOnlyLevelAndKeepsSourceDocumentUnchanged() throws Exception {
        var original=HudConfig.Document.defaults();
        var s=screen(427,240,original);
        press(s,"snap_on");
        var v=HudEditorViewport.fit(s.width,s.height);
        var b=HudPreview.classic(HudElement.LEVEL,s.width,s.height,FONT);
        double x=v.screenX(b.x()+2), y=v.screenY(b.y()+2), toY=v.screenY(b.y()+2-9);
        assertTrue(s.mouseClicked(x,y,0));
        assertTrue(s.mouseDragged(x,toY,0,0,toY-y));
        assertTrue(s.mouseReleased(x,toY,0));
        var after=HudLayout.resolve(draft(s).layout().get(HudElement.LEVEL),s.width,s.height,b);
        assertEquals(b.x(),after.x()); assertEquals(b.y()-9,after.y());
        assertTrue(s.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_UP, 0, 0));
        assertEquals(b.y()-10,HudLayout.resolve(draft(s).layout().get(HudElement.LEVEL),s.width,s.height,b).y());
        assertTrue(original.layout().get(HudElement.LEVEL).classic());
        for (var e:HudElement.values()) if(e!=HudElement.LEVEL)
            assertEquals(original.layout().get(e),draft(s).layout().get(e));
    }
    @Test void validatedCoordinatesReanchorResizeScaleAndVisibilityUseTheWorkingCopy() throws Exception {
        var s=screen(320,240,HudConfig.Document.defaults());
        press(s,"adjust"); press(s,"anchor.top_left");
        var fields=fields(s);
        fields.get(0).setValue("-"); press(s,"set_xy");
        assertEquals("-",fields(s).get(0).getValue());
        fields.get(0).setValue("34"); fields.get(1).setValue("21"); press(s,"set_xy");
        var p=draft(s).layout().get(HudElement.LEVEL);
        assertEquals(HudLayout.Anchor.TOP_LEFT,p.anchor()); assertEquals(34,p.x()); assertEquals(21,p.y());
        press(s,"anchor.bottom_right");
        var b=HudPreview.classic(HudElement.LEVEL,320,240,FONT);
        assertEquals(34,HudLayout.resolve(draft(s).layout().get(HudElement.LEVEL),320,240,b).x());
        assertEquals(21,HudLayout.resolve(draft(s).layout().get(HudElement.LEVEL),320,240,b).y());
        press(s,"larger"); assertEquals(110,draft(s).layout().get(HudElement.LEVEL).scale());
        press(s,"shown"); assertFalse(draft(s).layout().get(HudElement.LEVEL).visible());
        press(s,"reset_one"); assertTrue(draft(s).layout().get(HudElement.LEVEL).classic());
        press(s,"back_canvas"); press(s,"element.level"); press(s,"adjust");
        assertFalse(button(s,"shown").active); // blood replaces hunger and must not disappear
    }
    @Test void presetPageStoresNamedLayoutWithoutChangingRuntimeDocument() throws Exception {
        var original=HudConfig.Document.defaults(); var s=screen(320,240,original);
        press(s,"presets");
        fields(s).get(0).setValue("Мой HUD"); press(s,"save_as");
        assertEquals(original.layout(), draft(s).presets().get("Мой HUD")); assertTrue(original.presets().isEmpty());
        fields(s).get(0).setValue("../no"); press(s,"save_as");
        assertEquals(1,draft(s).presets().size());
    }
    private static HudLayout.Box resolved(HudEditorScreen s, HudElement e) throws Exception {
        return HudLayout.resolve(draft(s).layout().get(e),s.width,s.height,HudPreview.classic(e,s.width,s.height,FONT));
    }

    private static HudConfig.Document twoSeparateElements(int w,int h) {
        var l=HudLayout.preset(HudLayout.Builtin.CLASSIC);
        int other=0;
        for(var e:HudElement.values()) {
            int x=e==HudElement.LEVEL?20:e==HudElement.TARGET_BLOOD?70:150,
                y=e==HudElement.LEVEL?20:e==HudElement.TARGET_BLOOD?43:100+20*other++;
            var p=l.get(e);
            if(e==HudElement.TARGET_BLOOD)
                p=new HudLayout.Placement(HudLayout.Anchor.BOTTOM_RIGHT,0,0,50,false,false);
            if(e==HudElement.LEVEL)
                p=new HudLayout.Placement(HudLayout.Anchor.TOP_LEFT,0,0,150,true,false);
            l=l.with(e,HudLayout.placeAt(p,p.anchor(),w,h,HudPreview.classic(e,w,h,FONT),x,y,false));
        }
        return HudConfig.Document.defaults().withLayout(l);
    }

    private static void marquee(HudEditorScreen s, double x0,double y0,double x1,double y1) {
        var v=HudEditorViewport.fit(s.width,s.height);
        assertTrue(s.mouseClicked(v.screenX(x0),v.screenY(y0),0));
        assertTrue(s.mouseDragged(v.screenX(x1),v.screenY(y1),0,1,1));
        assertTrue(s.mouseReleased(v.screenX(x1),v.screenY(y1),0));
    }

    @Test void groupDragFromSelectedElementPreservesGeometryWhenClampedThenReturned() throws Exception {
        for (int[] size : List.of(new int[]{220,158},new int[]{427,240},new int[]{853,480})) {
            var original=twoSeparateElements(size[0],size[1]);
            var s=screen(size[0],size[1],original);
            press(s,"snap_on");
            var l=resolved(s,HudElement.LEVEL);
            var t=resolved(s,HudElement.TARGET_BLOOD);
            marquee(s,1,1,120,61);
            assertNotNull(button(s,"selection_count"));
            assertFalse(button(s,"adjust").active);
            assertSame(original,draft(s)); // selection itself is not a layout edit
            var v=HudEditorViewport.fit(s.width,s.height);
            double x=v.screenX(l.x()+1), y=v.screenY(l.y()+1);
            assertTrue(s.mouseClicked(x,y,0));
            assertTrue(s.mouseDragged(v.screenX(s.width+500),v.screenY(s.height+500),0,1,1));
            var cl=resolved(s,HudElement.LEVEL);var ct=resolved(s,HudElement.TARGET_BLOOD);
            assertEquals(t.x()-l.x(),ct.x()-cl.x());assertEquals(t.y()-l.y(),ct.y()-cl.y());
            assertTrue(cl.x()+cl.w()<=s.width && ct.x()+ct.w()<=s.width);
            assertTrue(cl.y()+cl.h()<=s.height && ct.y()+ct.h()<=s.height);
            // Return from the clamped edge to a pointer delta anchored at the original mouse press.
            assertTrue(s.mouseDragged(v.screenX(l.x()+5),v.screenY(l.y()+4),0,-1,-1));
            assertTrue(s.mouseReleased(v.screenX(l.x()+5),v.screenY(l.y()+4),0));
            assertEquals(l.x()+4,resolved(s,HudElement.LEVEL).x());
            assertEquals(l.y()+3,resolved(s,HudElement.LEVEL).y());
            assertEquals(t.x()+4,resolved(s,HudElement.TARGET_BLOOD).x());
            assertEquals(t.y()+3,resolved(s,HudElement.TARGET_BLOOD).y());
            for(var e:HudElement.values()) {
                var old=original.layout().get(e);var after=draft(s).layout().get(e);
                if(e!=HudElement.LEVEL && e!=HudElement.TARGET_BLOOD)assertEquals(old,after);
                else {assertEquals(old.anchor(),after.anchor());assertEquals(old.scale(),after.scale());assertEquals(old.visible(),after.visible());}
            }
            assertTrue(s.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_UP,0,org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT));
            assertEquals(l.y()-7,resolved(s,HudElement.LEVEL).y());
            assertEquals(t.y()-7,resolved(s,HudElement.TARGET_BLOOD).y());
        }
    }

    @Test void gapBetweenSelectedItemsStartsMarqueeAndEmptyClickClearsSelection() throws Exception {
        var original=twoSeparateElements(427,240);
        var s=screen(427,240,original);
        marquee(s,1,1,120,61);
        assertFalse(button(s,"adjust").active);
        // Clicking an already selected member preserves the group even without dragging.
        var v=HudEditorViewport.fit(s.width,s.height);
        var b=resolved(s,HudElement.LEVEL);
        assertTrue(s.mouseClicked(v.screenX(b.x()+1),v.screenY(b.y()+1),0));
        assertTrue(s.mouseReleased(v.screenX(b.x()+1),v.screenY(b.y()+1),0));
        assertNotNull(button(s,"selection_count"));
        assertSame(original,draft(s));
        // Here the pointer is inside the group's bounding union, but outside both element boxes.
        assertTrue(s.mouseClicked(v.screenX(55),v.screenY(36),0));
        assertTrue(s.mouseReleased(v.screenX(55),v.screenY(36),0));
        assertNotNull(button(s,"selection_none"));
        assertFalse(button(s,"adjust").active);
        assertSame(original,draft(s));
        // Reverse-direction marquee intersects only the level; per-element controls come back.
        marquee(s,55,36,18,18);
        assertTrue(button(s,"adjust").active);
        assertNotNull(button(s,"element.level"));
        press(s,"adjust");
        assertEquals(2,fields(s).size());
    }

    @Test void resizeKeepsSelectionButRebasesMotionAndNamedPresetCapturesOnlyLayout() throws Exception {
        var s=screen(427,240,twoSeparateElements(427,240));
        marquee(s,1,1,120,61);
        var previous=draft(s);
        s.width=640;s.height=400;
        var rebuild=Screen.class.getDeclaredMethod("rebuildWidgets");
        rebuild.setAccessible(true); rebuild.invoke(s);
        assertSame(previous,draft(s));
        assertNotNull(button(s,"selection_count"));
        var l=resolved(s,HudElement.LEVEL);var t=resolved(s,HudElement.TARGET_BLOOD);
        assertTrue(s.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT,0,0));
        assertEquals(l.x()+1,resolved(s,HudElement.LEVEL).x());
        assertEquals(t.x()+1,resolved(s,HudElement.TARGET_BLOOD).x());
        var moved=draft(s).layout();
        press(s,"presets");
        fields(s).get(0).setValue("Grouped");
        press(s,"save_as");
        assertEquals(moved,draft(s).presets().get("Grouped"));
        press(s,"back_canvas");
        assertNotNull(button(s,"selection_count"));
        // Select a single member via cycling, then use the existing adjustment workflow.
        press(s,"selection_count");
        assertTrue(button(s,"adjust").active);
    }

    @Test void canvasProjectionHasInverseAndContainsAllFourEdges() {
        for (int[] size:List.of(new int[]{320,240}, new int[]{643,361}, new int[]{1400,360})) {
            var v=HudEditorViewport.fit(size[0],size[1]);
            assertTrue(v.left() >= 4); assertTrue(v.top() >= 32);
            assertTrue(v.screenY(size[1]) <= size[1]-52);
            for(double x: new double[]{0.01,size[0]/2.0,size[0]-0.01})
                for(double y:new double[]{0.01,size[1]/2.0,size[1]-0.01}) {
                    assertTrue(v.contains(v.screenX(x),v.screenY(y)));
                    assertEquals(x,v.hudX(v.screenX(x)),1e-8);
                    assertEquals(y,v.hudY(v.screenY(y)),1e-8);
                }
            assertFalse(v.contains(v.left()-1,v.top()));
        }
    }
}
