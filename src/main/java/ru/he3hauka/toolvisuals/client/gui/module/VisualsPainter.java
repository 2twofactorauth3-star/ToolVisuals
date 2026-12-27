package ru.he3hauka.toolvisuals.client.gui.module;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.crosshair.CrosshairPainter;
import ru.he3hauka.toolvisuals.client.gui.module.MenuLayoutScreen.Slot;
import ru.he3hauka.toolvisuals.client.gui.render.UiFont;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.render.UiSprites;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

final class VisualsPainter {
    private final VisualsScreen ui;

    VisualsPainter(VisualsScreen ui) {
        this.ui = ui;
    }

    void drawModules(GuiGraphicsExtractor g, int mx, int my) {
        if (ui.sidebar) {
            UiPaint.rounded(g, ui.px+12, ui.py+54, ui.modulesLeft()-22, ui.sidebarHeight, 10, UiPaint.alpha(ui.palette.inset, ui.opacity));
        } else {
            UiPaint.rounded(g,ui.px+16,ui.py+56,ui.moduleWidth-32,34,8,UiPaint.alpha(ui.palette.inset,ui.opacity));
        }
        drawButtons(g, ui.chrome.stream().filter(slot -> slot.button.kind == TAB).toList(), mx, my, ui.opacity);
        g.enableScissor(ui.px + ui.modulesLeft(), ui.modulesTop(), ui.px + ui.moduleWidth - 12, ui.modulesBottom());
        for (var entry : ui.moduleIds.entrySet()) {
            var b = entry.getKey(); boolean chosen = entry.getValue() == ui.selectedModule;
            int width = b.getWidth() + ui.MODULE_ACTION_WIDTH;
            int height = b.getHeight();
            boolean hovered=mx>=b.getX()&&mx<b.getX()+width&&my>=b.getY()&&my<b.getY()+height;
            int fill=chosen?ui.palette.selected:UiPalette.mix(ui.palette.raised,ui.palette.hover,hovered?.45f:0);
            UiPaint.rounded(g,b.getX(),b.getY(),width,height,ui.newLayout()?10:8,UiPaint.alpha(fill,ui.opacity));
            if (ui.config.menuAppearance().activeStripe() && ui.config.active(entry.getValue()))
                UiPaint.rounded(g,b.getX()+4,b.getY()+9,2,height-18,1,UiPaint.alpha(ui.palette.accent,ui.opacity));
        }
        int hitY = my >= ui.modulesTop() && my < ui.modulesBottom() && ui.expandedChoice == null ? my : -1000;
        drawButtons(g, ui.modules, ui.expandedChoice == null ? mx : -1000, hitY, ui.opacity); g.disableScissor();
        if(ui.moduleIds.isEmpty()){
            if(ui.moduleQuery.isBlank())UiPaint.centered(g,ui.tr("favorites.empty").getString(),ui.px+ui.modulesLeft()+8,ui.py+124,ui.moduleWidth-ui.modulesLeft()-24,48,.85f,ui.palette.muted,ui.opacity);
            else drawEmptySearch(g,mx,my);
        }
        drawScrollbar(g, ui.px + ui.moduleWidth - 11, ui.modulesTop()+2, ui.moduleTrack(), ui.moduleScroll.value(), ui.maxModuleScroll(), ui.opacity);
        if (!ui.sidebar) g.fill(ui.px + 18, ui.py + ui.ph - 43, ui.px + ui.moduleWidth - 18, ui.py + ui.ph - 42, UiPaint.alpha(ui.palette.border, ui.opacity * .45f));
        UiPaint.icon(g,UiPaint.Icon.SEARCH,ui.px+ui.modulesLeft()+9,ui.searchBarTop()+8,12,ui.moduleSearch.isFocused()?ui.palette.accentText:ui.palette.muted,ui.opacity);
        if(ui.moduleQuery.isEmpty()&&!ui.moduleSearch.isFocused())UiPaint.baseline(g,UiPaint.fit(g,ui.tr("module_search.hint"),ui.moduleSearch.getWidth(),.8f),ui.moduleSearch.getX(),UiPaint.textBaseline(g,ui.moduleSearch.getY(),28,.8f),.8f,ui.palette.faint,ui.opacity);
        ui.moduleSearch.setTextColor(ui.palette.text);ui.moduleSearch.extractRenderState(g,mx,my,0);
    }
    void drawEmptySearch(GuiGraphicsExtractor g,int mx,int my){
        int w=Math.min(480,ui.moduleWidth-ui.modulesLeft()-32),h=Math.min(176,ui.ph-168),x=ui.px+ui.modulesLeft()+(ui.moduleWidth-ui.modulesLeft()-w)/2,y=ui.py+112;
        UiPaint.surface(g,x,y,w,h,10,ui.palette.inset,ui.palette.border,ui.opacity);
        boolean roomy=h>=144&&w>=310;
        if(roomy){
            UiPaint.rounded(g,x+16,y+16,32,32,8,UiPaint.alpha(ui.palette.selected,ui.opacity));
            UiPaint.icon(g,UiPaint.Icon.SEARCH,x+24,y+24,16,ui.palette.accentText,ui.opacity);
        }
        float titleX=x+(roomy?60:16);
        float titleScale=h<116?.88f:.95f;
        UiPaint.baseline(g,UiPaint.fit(g,ui.tr("module_search.empty"),x+w-16-titleX,titleScale),titleX,
                UiPaint.textBaseline(g,y+(h<116?8:14),h<116?22:30,titleScale),titleScale,ui.palette.text,ui.opacity);
        if(h>=116){
            int lineY=y+(roomy?57:45),bottom=ui.feedbackButton.getY()-9;
            float scale=w<310?.72f:.8f;
            String text=ui.tr("module_search.contact").getString();
            var lines=new ArrayList<String>();String line="";
            for(String word:text.split("\\s+")){
                String next=line.isEmpty()?word:line+" "+word;
                if(!line.isEmpty()&&UiPaint.textWidth(g,next,scale)>w-32){lines.add(line);line=word;}else line=next;
            }
            if(!line.isEmpty())lines.add(line);
            int maximum=Math.max(1,(bottom-lineY)/18);
            for(int i=0;i<Math.min(maximum,lines.size());i++)UiPaint.baseline(g,
                    UiPaint.fit(g,Component.literal(lines.get(i)),w-32,scale),x+16,UiPaint.textBaseline(g,lineY+i*18,18,scale),scale,ui.palette.muted,ui.opacity);
        }
        ui.feedbackButton.frame(ui.palette,ui.opacity,ui.elapsed);ui.feedbackButton.extractRenderState(g,mx,my,0);
    }
    void drawPane(GuiGraphicsExtractor g, int mx, int my, float alpha) {
        UiPaint.baseline(g, UiPaint.fit(g, Component.literal(ui.selectedModule.title), ui.paneWidth - 82, 1), ui.paneX,
                UiPaint.textBaseline(g, ui.paneTop, 26, 1), 1, ui.palette.text, alpha);
        if (!ui.denseFilters() && !(ui.crosshair() && ui.ph < 380)) drawDescription(g, alpha);
        if (ui.crosshair()) drawCrosshairPreview(g, alpha);
        if (ui.noRender()) {
            UiPaint.surface(g,ui.paneX,ui.paneTop+ui.searchOffset(),ui.paneWidth,30,6,ui.palette.field,ui.search.isFocused()?ui.palette.accent:ui.palette.border,alpha);
            UiPaint.icon(g, UiPaint.Icon.SEARCH, ui.paneX + 9, ui.paneTop + ui.searchOffset() + 8, 13, ui.palette.faint, alpha);
            if (ui.search.getValue().isEmpty()) {
                g.pose().pushMatrix(); g.pose().translate(0, UiFont.centeredTextOffset(ui.search.getHeight()));
                g.text(UiFont.get(), ui.tr("ui.search"), ui.search.getX(), ui.search.getY(), UiPaint.alpha(ui.palette.faint, alpha), false);
                g.pose().popMatrix();
            }
            ui.search.setTextColor(UiPaint.alpha(ui.palette.text, alpha)); ui.search.setAlpha(alpha); ui.search.extractRenderState(g, mx, my, 0);
        }
        drawButtons(g, ui.paneControls, ui.expandedChoice == null ? mx : -1000, my, alpha);
        g.enableScissor(ui.listX, ui.listY, ui.listX + ui.listWidth, ui.listBottom);
        for (var row : ui.rows) {
            if(!ui.noRender()&&row.visible)UiPaint.rounded(g,row.getX(),row.getY(),row.getWidth(),54,7,UiPaint.alpha(ui.palette.raised,alpha*.75f));
            if (row instanceof VisualsButton button) button.frame(ui.palette, alpha, ui.elapsed);
            row.extractRenderState(g, ui.expandedChoice == null ? mx : -1000, my >= ui.listY && my < ui.listBottom ? my : -1000, 0);
        }
        g.disableScissor();
        if (ui.noRender() && ui.filtered.isEmpty()) UiPaint.centered(g, ui.tr("no_results").getString(), ui.listX, ui.listY + 12, ui.listWidth, 30, .9f, ui.palette.muted, alpha);
        drawScrollbar(g, ui.paneX + ui.paneWidth - 3, ui.listY, ui.listBottom - ui.listY, ui.scroll.value(), ui.maxScroll(), alpha);
        g.fill(ui.paneX, ui.paneBottom - 34, ui.paneX + ui.paneWidth, ui.paneBottom - 33, UiPaint.alpha(ui.palette.border, alpha * .45f));
    }
    int previewTop() { return ui.paneTop + (ui.ph < 380 ? 34 : 61); }
    void drawCrosshairPreview(GuiGraphicsExtractor g, float alpha) {
        int top = previewTop(), h = ui.listY - top - 10;
        UiPaint.rounded(g, ui.paneX, top, ui.paneWidth, h, 8, UiPaint.alpha(0xff263b43, alpha));
        g.enableScissor(ui.paneX, top, ui.paneX + ui.paneWidth, top + h);
        UiPaint.rounded(g, ui.paneX + ui.paneWidth / 2f, top, ui.paneWidth / 2f, h, 0, UiPaint.alpha(0xffaeb6b1, alpha));
        float attack = Math.clamp((System.nanoTime() - ui.crosshairPreviewStart) / 900_000_000f, 0, 1);
        float radius = ui.config.number(VisualSetting.CROSSHAIR_SIZE) + ui.config.number(VisualSetting.CROSSHAIR_GAP)
                + (ui.config.flag(VisualSetting.CROSSHAIR_DYNAMIC) ? ui.config.number(VisualSetting.CROSSHAIR_SPREAD) : 0)
                + ui.config.number(VisualSetting.CROSSHAIR_THICKNESS) / 2 + ui.config.number(VisualSetting.CROSSHAIR_OUTLINE_WIDTH);
        if(ui.config.value(VisualSetting.CROSSHAIR_STYLE)==3)radius=17*ui.config.number(VisualSetting.CROSSHAIR_CUSTOM_SCALE)*(1+ui.config.number(VisualSetting.CROSSHAIR_SPREAD)/16);
        float zoom = Math.max(1, Math.min(3, (h - 22) / (radius * 2)));
        for (int side = 0; side < 2; side++) {
            float cx = ui.paneX + ui.paneWidth * (.25f + side * .5f), cy = top + (h - 14) / 2f;
            g.pose().pushMatrix(); g.pose().translate(cx, cy);
            float scale = (side == 0 ? 1 : zoom) / UiSprites.pixelsPerUnit(g);
            g.pose().scale(scale, scale); CrosshairPainter.draw(g, 0, 0, attack, alpha); g.pose().popMatrix();
        }
        UiPaint.centered(g, ui.tr("crosshair.preview").getString(), ui.paneX, top + h - 21, ui.paneWidth, 20, .7f, 0xfff0f3f1, alpha);
        g.disableScissor();
    }
    void drawScrollbar(GuiGraphicsExtractor g, float x, float y, float track, float value, float maximum, float alpha) {
        if (maximum <= 0) return; float thumb = Math.max(20, track * track / (track + maximum));
        UiPaint.rounded(g, x, y, 2, track, 1, UiPaint.alpha(ui.palette.track, alpha * .45f));
        UiPaint.rounded(g, x, y + (track - thumb) * value / maximum, 2, thumb, 1, UiPaint.alpha(ui.palette.accent, alpha * .8f));
    }
    void drawButtons(GuiGraphicsExtractor g, List<Slot> buttons, int mx, int my, float alpha) {
        for (Slot slot : buttons) { slot.button.frame(ui.palette, alpha, ui.elapsed); slot.button.extractRenderState(g, mx, my, 0); }
    }
    void drawHint(GuiGraphicsExtractor g, int mx, int my) {
        VisualsButton hovered = null;
        for (Slot slot : ui.chrome) if (slot.button.showsHint()) hovered = slot.button;
        for (Slot slot : ui.modules) if (slot.button.showsHint()) hovered = slot.button;
        for (Slot slot : ui.paneControls) if (slot.button.showsHint()) hovered = slot.button;
        for (var row : ui.rows) if (row instanceof VisualsButton b && b.showsHint() && my >= ui.listY && my < ui.listBottom) hovered = b;
        if (hovered == null) return;
        String text = UiPaint.fit(g, hovered.detail, Math.min(340, ui.viewport.width - 44), .8f);
        float w = UiPaint.textWidth(g, text, .8f) + 22;
        float x = Math.clamp(mx + 12, 8, ui.viewport.width - w - 8), y = Math.clamp(my + 18, 8, ui.viewport.height - 37);
        g.nextStratum(); UiPaint.rounded(g, x, y, w, 28, 6, ui.palette.hover);
        UiPaint.baseline(g, text, x + 11, UiPaint.textBaseline(g, y, 28, .8f), .8f, ui.palette.text, ui.opacity);
    }

    private void drawDescription(GuiGraphicsExtractor g, float alpha) {
        float width = ui.paneWidth - 2;
        String description = ui.selectedModule.description().getString();
        if (ui.selectedModule == VisualModule.AGENTS && UiPaint.textWidth(g, description, .8f) > width) {
            int boundary = description.indexOf(". ") + 1;
            if (boundary > 0) {
                descriptionLine(g, description.substring(0, boundary), 29, 14, width, alpha);
                descriptionLine(g, description.substring(boundary + 1), 43, 14, width, alpha);
                return;
            }
        }
        descriptionLine(g, description, 31, 21, width, alpha);
    }

    private void descriptionLine(GuiGraphicsExtractor g, String text, int offset, int height, float width, float alpha) {
        UiPaint.baseline(g, UiPaint.fit(g, Component.literal(text), width, .8f), ui.paneX,
                UiPaint.textBaseline(g, ui.paneTop + offset, height, .8f), .8f, ui.palette.muted, alpha);
    }
}
