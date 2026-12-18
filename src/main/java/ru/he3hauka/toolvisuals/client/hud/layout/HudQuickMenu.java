package ru.he3hauka.toolvisuals.client.hud.layout;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.config.ClientConfig;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.hud.layout.resize.HudScale;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;

/** One instance per chat screen. All coordinates here are unanimated GUI pixels. */
public final class HudQuickMenu {
    private static final int HEADER = 23, ROW = 25;
    private HudElement target;
    private VisualSetting part;
    private HudGrouping grouping;
    private boolean locked;
    private int x, y, width, height;

    public HudElement target() { return target; }
    public void close() { target = null; grouping = null; part = null; }

    public void open(ClientConfig config, HudElement element, double mx, double my, int w, int h) {
        target = element;
        part = HudPlacement.partAt(element,mx,my);
        grouping = HudGrouping.resolve(config,element,part);
        locked = config.hudLocked(element);
        width = Math.min(196, Math.max(1,w - 8));
        height = HEADER + ROW * (locked ? 1 : grouping == null ? 2 : 3) + 5;
        x = Math.clamp((int)mx + 4, 4, Math.max(4,w - width - 4));
        y = Math.clamp((int)my + 4, 4, Math.max(4,h - height - 19));
    }

    public boolean contains(double mx, double my) {
        return target != null && mx >= x && mx < x + width && my >= y && my < y + height;
    }

    public void choose(ClientConfig config, double mx, double my, int w, int h) {
        var box = HudPlacement.bounds().get(target);
        if (!contains(mx,my) || box == null || locked != config.hudLocked(target)) return;
        int offset = (int)my - y - HEADER;
        if (offset < 0 || offset >= height - HEADER - 5) return;
        int row = offset / ROW;
        if (row == 0) {
            config.toggleHudLock(target,HudPosition.fromPixels(box.x,box.y,w,h,box.width,box.height));
        } else if (!locked && grouping != null && row == 1) {
            if (grouping.equals(HudGrouping.resolve(config,target,part)))
                config.setValue(grouping.setting(),grouping.value());
        } else if (!locked) {
            HudScale.toggleWheel(target,config);
        }
    }

    public void draw(GuiGraphicsExtractor g, ClientConfig config, int mx, int my) {
        var p = new UiPalette(config.lightTheme() ? 1 : 0);
        UiPaint.surface(g,x,y,width,height,9,p.panel,p.border,1);
        label(g, tr("element." + target.id),x+11,y+1,HEADER-1,.71f,p.muted);
        row(g,p,0,mx,my,UiPaint.Icon.KEY,tr(locked ? "unlock" : "lock"),locked);
        if (locked) return;
        if (grouping != null) {
            String key = grouping.label();
            row(g,p,1,mx,my,grouping.join() ? UiPaint.Icon.BACK : UiPaint.Icon.ARROW,
                    key.startsWith("setting.") ? UiI18n.tr("toolvisuals." + key) : tr(key),false);
        }
        boolean wheel = HudScale.enabled(target,config);
        row(g,p,grouping == null ? 1 : 2,mx,my,UiPaint.Icon.SETTINGS,tr(wheel ? "wheel_on" : "wheel_off"),wheel);
    }

    private static Component tr(String key) { return UiI18n.tr("toolvisuals.hud." + key); }

    private void row(GuiGraphicsExtractor g, UiPalette p, int index, int mx, int my,
                     UiPaint.Icon icon, Component title, boolean active) {
        int top = y + HEADER + index * ROW;
        if (contains(mx,my) && my >= top && my < top + ROW)
            UiPaint.rounded(g,x+4,top,width-8,ROW-1,6,p.hover);
        UiPaint.icon(g,icon,x+11,top+6,12,active ? p.accentText : p.muted,1);
        label(g,title,x+29,top,ROW-1,.78f,active ? p.accentText : p.text);
    }

    private void label(GuiGraphicsExtractor g, Component text, int left, int top, int h, float scale, int color) {
        String fitted = UiPaint.fit(g,text,Math.max(1,x+width-left-9),scale);
        UiPaint.baseline(g,fitted,left,UiPaint.textBaseline(g,top,h,scale),scale,color,1);
    }
}
