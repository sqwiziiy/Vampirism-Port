package de.teamlapen.vampirism.client.gui.hud;

import de.teamlapen.vampirism.config.VampirismConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Stateless painting. Producers supply live values or editor samples; no player, packet or world access. */
public final class HudArt {
    private static final ResourceLocation ICONS = new ResourceLocation("vampirism", "textures/gui/icons.png");
    // All callers are on the render thread. Retain one geometry record per group, never one per entity.
    private static final Cache[] GEOMETRY = new Cache[HudElement.values().length];
    static {
        for (int i = 0; i < GEOMETRY.length; i++) GEOMETRY[i] = new Cache();
    }
    private static final class Cache {
        HudLayout.Box original, resolved;
        HudLayout.Placement placement;
        int sw, sh;
    }
    private HudArt() {}
    private static HudLayout.Box bounds(HudElement element, int x, int y, int w, int h) {
        Cache c = GEOMETRY[element.ordinal()];
        var b = c.original;
        if (b == null || b.x() != x || b.y() != y || b.w() != w || b.h() != h) {
            c.original = new HudLayout.Box(x,y,w,h);
            c.placement = null;
        }
        return c.original;
    }

    public enum Draw {
        SKIP, CLASSIC, TRANSFORMED;
        public void end(GuiGraphics g) { if (this == TRANSFORMED) g.pose().popPose(); }
    }
    public static Draw begin(GuiGraphics g, HudElement element, HudLayout layout, int sw, int sh, HudLayout.Box original) {
        var p = layout.get(element);
        if (!p.visible()) return Draw.SKIP;
        if (p.classic() && p.scale() == 100 && p.x() == 0 && p.y() == 0) return Draw.CLASSIC;
        Cache c = GEOMETRY[element.ordinal()];
        if (c.original != original || c.placement != p || c.sw != sw || c.sh != sh) {
            c.sw = sw; c.sh = sh; c.placement = p; c.original = original;
            c.resolved = HudLayout.resolve(p, sw, sh, original);
        }
        var b = c.resolved;
        float scale = HudLayout.fitScale(p, sw, sh, original);
        g.pose().pushPose();
        g.pose().translate(b.x(), b.y(), 0);
        g.pose().scale(scale, scale, 1);
        g.pose().translate(-original.x(), -original.y(), 0);
        return Draw.TRANSFORMED;
    }
    static HudLayout.Box levelBounds(int w, int h, Font f, String text) {
        return levelBounds(w,h,f.width(text),f.lineHeight,VampirismConfig.CLIENT.guiLevelOffsetX.get(),
                VampirismConfig.CLIENT.guiLevelOffsetY.get());
    }
    static HudLayout.Box levelBounds(int w,int h,int tw,int lineHeight,int legacyX,int legacyY) {
        // Keep the original division order for odd logical widths; include the 4-direction outline.
        return bounds(HudElement.LEVEL, (w-tw)/2 + legacyX-1, h-legacyY-1,tw+2,lineHeight+2);
    }
    public static void level(GuiGraphics g, HudLayout l, int w, int h, String text, int color) {
        Font f = Minecraft.getInstance().font;
        var b = levelBounds(w,h,f,text);
        var draw = begin(g,HudElement.LEVEL,l,w,h,b);
        if (draw == Draw.SKIP) return;
        try {
            int x = b.x()+1, y = b.y()+1;
            g.drawString(f,text,x+1,y,0,false);
            g.drawString(f,text,x-1,y,0,false);
            g.drawString(f,text,x,y+1,0,false);
            g.drawString(f,text,x,y-1,0,false);
            g.drawString(f,text,x,y,color,false);
        } finally { draw.end(g); }
    }

    static HudLayout.Box bloodBounds(int w, int top) { return bounds(HudElement.BLOOD,w/2+10,top,81,9); }
    public static void blood(GuiGraphics g, HudLayout l, int w, int h, int top, int blood, int maxBlood) {
        var b = bloodBounds(w,top);
        var draw = begin(g,HudElement.BLOOD,l,w,h,b);
        if (draw == Draw.SKIP) return;
        try {
            int blood2 = blood-20, maxBlood2 = maxBlood-20;
            for (int i=0; i<10; i++) {
                int idx = i*2+1, x = b.x()+72-i*8;
                g.blit(ICONS,x,top,0,idx<=maxBlood2?9:0,9,9);
                if (idx<blood) {
                    g.blit(ICONS,x,top,9,idx<blood2?9:0,9,9);
                    if (idx==blood2) g.blit(ICONS,x,top,18,9,9,9);
                } else if (idx==blood) g.blit(ICONS,x,top,18,0,9,9);
            }
        } finally { draw.end(g); }
    }
    static HudLayout.Box progressBounds(int w,int h) { return bounds(HudElement.FEED_PROGRESS,w/2-8,h/2+12,16,2); }
    public static void progress(GuiGraphics g,HudLayout l,int w,int h,int progressWidth) {
        var b = progressBounds(w,h);
        var draw = begin(g,HudElement.FEED_PROGRESS,l,w,h,b);
        if (draw == Draw.SKIP) return;
        try {
            g.blit(ICONS,b.x(),b.y(),0,19,16,2);
            g.blit(ICONS,b.x(),b.y(),16,19,progressWidth,2);
        } finally { draw.end(g); }
    }
    static HudLayout.Box targetBounds(int w,int h,Font f,String label) {
        return targetBounds(w,h,label==null?0:f.width(label),f.lineHeight,label!=null);
    }
    static HudLayout.Box targetBounds(int w,int h,int textWidth,int lineHeight,boolean hasLabel) {
        int center=w/2, tx=center-textWidth/2;
        int left=Math.min(center-18,tx), right=Math.max(center+18,tx+textWidth+1);
        return bounds(HudElement.TARGET_BLOOD,left,h/2+17,right-left,hasLabel?7+lineHeight+1:5);
    }
    public static void target(GuiGraphics g,HudLayout l,int w,int h,float relative,int color,String text) {
        Font f=Minecraft.getInstance().font;
        var b=targetBounds(w,h,f,text);
        var draw=begin(g,HudElement.TARGET_BLOOD,l,w,h,b);
        if (draw == Draw.SKIP) return;
        try {
            int x=w/2-18,y=b.y();
            int filled=Math.round(34*Mth.clamp(relative,0F,1F));
            g.fill(x,y,x+36,y+5,0x99000000);
            g.fill(x+1,y+1,x+1+filled,y+4,color==0x099022?0xCC229933:0xCCAA1111);
            if (text!=null) g.drawString(f,text,w/2-f.width(text)/2,y+7,0xFFE6E6E6,true);
        } finally { draw.end(g); }
    }
    public static HudLayout.Box actionBounds(int w,int h,int count,boolean selected) {
        int first=w-24,last=first-20*(count-1),border=selected?2:0;
        int left=count==1?last-border:last;
        return bounds(HudElement.ACTIONS,left,h-58-border,first+16+border-left,16+2*border);
    }
    public static void actionIcon(GuiGraphics g,ResourceLocation texture,int x,int y,float percentage,boolean selected) {
        if (selected) g.fill(x-2,y-2,x+18,y+18,0xAA3FA1BF);
        g.blit(texture,x,y,0,0,0,16,16,16,16);
        if (percentage<0F) g.fill(x,y,x+16,y+Math.round(16*Math.min(1F,-percentage)),0xAA202020);
        else if (percentage>0F) g.fill(x,y+16-Math.round(16*Math.min(1F,percentage)),x+16,y+16,0x6600FF55);
    }
}
