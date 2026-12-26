package de.teamlapen.vampirism.client.gui.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.ResourceLocation;

/** Preview fixture. Only shared draw paths and client resources; does not call gameplay callbacks. */
public final class HudPreview {
    private static final ResourceLocation RAGE = new ResourceLocation("vampirism","textures/actions/vampire_rage.png");
    private static final ResourceLocation BAT = new ResourceLocation("vampirism","textures/actions/bat.png");
    private HudPreview() {}
    public static HudLayout.Box classic(HudElement e,int w,int h) {
        return classic(e, w, h, Minecraft.getInstance().font);
    }
    public static HudLayout.Box classic(HudElement e,int w,int h,Font font) {
        return switch(e) {
            case LEVEL -> HudArt.levelBounds(w,h,font,"14");
            case BLOOD -> HudArt.bloodBounds(w,h-39);
            case FEED_PROGRESS -> HudArt.progressBounds(w,h);
            case TARGET_BLOOD -> HudArt.targetBounds(w,h,font,"7/10");
            case ACTIONS -> HudArt.actionBounds(w,h,2,true);
        };
    }
    public static void draw(GuiGraphics g,HudElement e,HudLayout l,int w,int h) {
        switch(e) {
            case LEVEL -> HudArt.level(g,l,w,h,"14",0xAB44E0);
            case BLOOD -> HudArt.blood(g,l,w,h,h-39,15,20);
            case FEED_PROGRESS -> HudArt.progress(g,l,w,h,10);
            case TARGET_BLOOD -> HudArt.target(g,l,w,h,.7F,0xFF0000,"7/10");
            case ACTIONS -> {
                var draw=HudArt.begin(g,e,l,w,h,classic(e,w,h));
                if(draw==HudArt.Draw.SKIP) return;
                try {
                    HudArt.actionIcon(g,RAGE,w-24,h-58,.45F,true);
                    HudArt.actionIcon(g,BAT,w-44,h-58,-.35F,false);
                } finally { draw.end(g); }
            }
        }
    }
}
