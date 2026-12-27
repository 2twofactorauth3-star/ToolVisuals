package ru.he3hauka.toolvisuals.client.hud.layout;

import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.hud.agents.HudAgents;


public final class HudPanels {
    private static final EnumMap<HudElement,Transition> transitions = new EnumMap<>(HudElement.class);
    private static long now, frame;
    private static HudStyle style = HudStyle.CLASSIC;
    private static int accent;
    private static Transition active;
    private static HudElement current;

    static final class Transition {
        float width,height,enter;
        long seen,time;
        float x,y,w,h,r;
        int color;
        void update(float targetW,float targetH,long tick,long nanos) {
            float dt=Math.clamp((nanos-time)*1e-9f,0,.1f);
            if(time==0 || seen<tick-1 || nanos-time>350_000_000L) {
                width=targetW; height=targetH; enter=.85f;
            } else {
                float t=1-(float)Math.exp(-19*dt);
                width=approach(width,targetW,t); height=approach(height,targetH,t);
                enter=approach(enter,1,t);
            }
            seen=tick; time=nanos; color=0;
        }
        private static float approach(float a,float b,float t) {
            return Math.abs(a-b)<.001f ? b : a+(b-a)*t;
        }
    }

    static void begin() {
        frame++; now=System.nanoTime();
        HudMask.clear();
    }

    public static HudStyle style(HudElement element) {
        var client=Minecraft.getInstance();
        return (client.gui.screen() instanceof HudEditorScreen editor ? editor.edits.theme
                : ToolVisualsClient.CONFIG.hudTheme()).get(element);
    }

    static Transition prepare(HudElement element,float w,float h,boolean interactive) {
        current = element;
        style=style(element);
        accent=ToolVisualsClient.CONFIG.lightTheme()?0xff7650ce:0xff9e80f5;
        active=null;
        if(!style.motion() || interactive) {
            transitions.remove(element);
            return null;
        }
        active=transitions.computeIfAbsent(element,key->new Transition());
        active.update(w,h,frame,now);
        return active;
    }

    public static void panel(GuiGraphicsExtractor g,float x,float y,float w,float h,float classicRadius,int fill) {
        float radius=switch(style.preset()) {
            case CLASSIC -> classicRadius;
            case MINIMAL -> 4;
            case PVP -> 3;
            case GLASS -> 9;
        };
        radius=Math.min(radius,Math.min(w,h)/2);
        float alpha=(fill>>>24)/255f*style.opacity()/100f;
        int background=UiPaint.alpha(fill,style.opacity()/100f);
        if (HudAgents.collecting() || style.blur()>0 || active!=null && active.color==0) {
            var point=g.pose().transformPosition(x,y,new org.joml.Vector2f());
            float left=point.x, top=point.y;
            float width=g.pose().m00()*w, height=g.pose().m11()*h, corner=radius*Math.min(g.pose().m00(),g.pose().m11());
            HudAgents.surface(current, left, top, width, height, corner);
            if(style.blur()>0) HudMask.add(left,top,width,height,corner,style.blur(),g.guiWidth(),g.guiHeight());
            if(active!=null && active.color==0) {
                active.x=left; active.y=top; active.w=width; active.h=height; active.r=corner; active.color=background;
            }
        }
        if(style.shadow()) for(int i=3;i>0;i--)
            UiPaint.rounded(g,x-i,y+2-i,w+2*i,h+2*i,radius+i,UiPaint.alpha(0x10201933,alpha));
        if(style.bordered()) {
            int edge=UiPaint.alpha(accent,.55f*alpha);
            UiPaint.rounded(g,x-1,y-1,w+2,h+2,radius+1,UiPaint.alpha(edge,.45f));
        }
        UiPaint.rounded(g,x,y,w,h,radius,background);
        if(style.gradient()) UiPaint.clippedGlow(g,x,y,w,h,radius,x+w*.12f,y,Math.max(w,h),accent,.42f*alpha);
        if(style.preset()==HudStyle.Preset.PVP)
            UiPaint.rounded(g,x+1,y+3,2,h-6,1,UiPaint.alpha(accent,alpha));
    }


    public static void finish(GuiGraphicsExtractor g) {
        if(HudPlacement.preview()) return;
        var iterator=transitions.entrySet().iterator();
        while(iterator.hasNext()) {
            var entry=iterator.next();
            var a=entry.getValue();
            if(a.seen==frame) continue;
            float remaining=1-(now-a.time)/145_000_000f;
            if(remaining<=0 || !ToolVisualsClient.CONFIG.available(entry.getKey().module)) {
                iterator.remove();
                continue;
            }
            float inset=a.h*(1-remaining)*.5f;
            UiPaint.rounded(g,a.x,a.y+inset,a.w,a.h*remaining,a.r,UiPaint.alpha(a.color,remaining));
        }
    }
}
