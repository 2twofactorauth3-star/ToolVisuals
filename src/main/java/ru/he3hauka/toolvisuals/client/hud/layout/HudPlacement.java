package ru.he3hauka.toolvisuals.client.hud.layout;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import org.joml.Vector2f;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.diagnostics.ModuleLog;
import ru.he3hauka.toolvisuals.client.hud.HudFormats;
import ru.he3hauka.toolvisuals.client.hud.VisualHud;
import ru.he3hauka.toolvisuals.client.hud.agents.HudAgents;
import ru.he3hauka.toolvisuals.client.hud.info.InfoHudPart;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.utility.bossbars.BossBars;

public final class HudPlacement {
    public static final class Bounds {
        public final float x, y, width, height;
        public Bounds(float x, float y, float width, float height) { this.x = x; this.y = y; this.width = width; this.height = height; }
        public boolean contains(double x, double y) { return x >= this.x && x <= this.x + width && y >= this.y && y <= this.y + height; }
    }
    private static final Map<HudElement, Bounds> BOUNDS = new EnumMap<>(HudElement.class);
    private static final Map<VisualSetting, Bounds> PARTS = new EnumMap<>(VisualSetting.class);
    private static HudFilter filter;

    public static void part(GuiGraphicsExtractor graphics, VisualSetting setting, float x, float y, float w, float h) {
        if (preview() || !(Minecraft.getInstance().gui.screen() instanceof ChatScreen)) return;
        var point = graphics.pose().transformPosition(x, y, new Vector2f());
        PARTS.put(setting, new Bounds(point.x, point.y, w * graphics.pose().m00(), h * graphics.pose().m11()));
    }

    static VisualSetting partAt(HudElement element, double x, double y) {
        for (var entry : PARTS.entrySet())
            if (entry.getKey().module == element.module && entry.getValue().contains(x,y)) return entry.getKey();
        return null;
    }
    public static boolean preview() { return filter != null; }
    public static boolean samples(){return preview()&&Minecraft.getInstance().gui.screen() instanceof HudEditorScreen editor&&editor.samples;}
    public static boolean show(VisualModule module) {
        return preview() ? filter.shows(module, ToolVisualsClient.CONFIG) : ToolVisualsClient.CONFIG.active(module);
    }
    public static Map<HudElement, Bounds> bounds() { return Map.copyOf(BOUNDS); }
    public static void updateBounds(HudElement element,Bounds bounds){BOUNDS.put(element,bounds);}
    public static void beginFrame() {
        if (preview()) return;
        BOUNDS.clear();
        PARTS.clear();
        HudPanels.begin();
        HudAgents.begin();
    }
    static void drawPreview(GuiGraphicsExtractor graphics, HudFilter scope) {
        BOUNDS.clear();
        HudMask.clear();
        filter = scope;
        try {
            HudAgents.begin();
            VisualHud.draw(graphics);
            if (show(VisualModule.BOSS_BAR_CUSTOMIZER)) BossBars.preview(graphics);
            HudAgents.draw(graphics);
        } finally {
            filter = null;
        }
    }
    public static float value(VisualSetting setting) {
        if (Minecraft.getInstance().gui.screen() instanceof HudEditorScreen editor && editor.edits.resetDefaults)
            for (var element : HudElement.values()) if (element.xSetting == setting || element.ySetting == setting) return (float)setting.initial;
        return ToolVisualsClient.CONFIG.number(setting);
    }
     
    public static void place(GuiGraphicsExtractor graphics, HudElement element, float x, float y, float width, float height) {
        if(!preview())ModuleLog.hud(element.module);
        var client = Minecraft.getInstance();
        var positions = client.gui.screen() instanceof HudEditorScreen editor ? editor.edits.positions : ToolVisualsClient.CONFIG.hudPositions();
        var position = positions.get(element);
        if(client.gui.screen() instanceof ChatHudAccess chat)position=chat.toolvisuals$hudDragging().position(element,position);
        float sx = graphics.pose().m00(), sy = graphics.pose().m11();
        double factor=client.gui.screen() instanceof HudEditorScreen editor?editor.edits.scales.getOrDefault(element,1d):ToolVisualsClient.CONFIG.hudScale(element);
        float screenWidth = graphics.guiWidth() / sx, screenHeight = graphics.guiHeight() / sy;
        float safeHeight=screenHeight;
        if(client.gui.screen() instanceof ChatScreen && InfoHudPart.forElement(element)!=null)
            safeHeight=Math.max(1,screenHeight-18/sy);
        var transition=HudPanels.prepare(element,width,height,preview() || client.gui.screen() instanceof ChatScreen);
        float visualW=transition==null ? width : transition.width*transition.enter;
        float visualH=transition==null ? height : transition.height*transition.enter;
        factor=Math.min(factor,Math.min(screenWidth/Math.max(1,visualW),safeHeight/Math.max(1,visualH)));
        float scaledWidth=(float)(visualW*factor),scaledHeight=(float)(visualH*factor);
        float fx=scaledWidth/Math.max(.001f,width), fy=scaledHeight/Math.max(.001f,height);
        float placedX = position == null ? x : HudFormats.position(screenWidth, scaledWidth, position.x);
        float placedY = position == null ? y : HudFormats.position(screenHeight, scaledHeight, position.y);
         
        placedX = Math.clamp(placedX, 0, Math.max(0, screenWidth - scaledWidth));
        float bottom = screenHeight - scaledHeight;
        if (client.gui.screen() instanceof ChatScreen && InfoHudPart.forElement(element) != null)
            bottom -= 18 / sy;
        placedY = Math.clamp(placedY, 0, Math.max(0, bottom));
        var origin = graphics.pose().transformPosition(placedX, placedY, new Vector2f());
        if (preview()||client.gui.screen() instanceof ChatScreen&&HudDragging.enabled(element,ToolVisualsClient.CONFIG)) {
            updateBounds(element, new Bounds(origin.x, origin.y, scaledWidth * sx, scaledHeight * sy));
        }
        graphics.pose().pushMatrix();graphics.pose().translate(placedX-x*fx,placedY-y*fy);graphics.pose().scale(fx,fy);
    }
}
