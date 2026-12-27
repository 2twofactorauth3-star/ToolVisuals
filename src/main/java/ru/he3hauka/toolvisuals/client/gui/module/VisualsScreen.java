package ru.he3hauka.toolvisuals.client.gui.module;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.gui.input.GuiMovement;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

public class VisualsScreen extends MenuLayoutScreen {
    final VisualsHeader header = new VisualsHeader(this);
    final ModuleNavigation navigation = new ModuleNavigation(this);
    final SettingsRows settings = new SettingsRows(this);
    final VisualsPainter paint = new VisualsPainter(this);
    final SettingChoices choices = new SettingChoices(this);
    final SettingWidgets widgets = new SettingWidgets(this);

    public VisualsScreen() {
        this(null);
    }

    public VisualsScreen(VisualModule module) {
        super(module);
    }

    void openSettings(VisualModule module) {
        navigation.openSettings(module);
    }

    @Override protected void init() {
        header.build();
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        if (minecraft.level == null) extractPanorama(g, partial);
        g.fill(0, 0, width, height, UiPaint.alpha(0x48060910, opening.value()));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        refreshServerPolicy();
        if (width != g.guiWidth() || height != g.guiHeight()) { resize(g.guiWidth(), g.guiHeight()); return; }
        long now = System.nanoTime(); elapsed = Math.clamp((now - lastFrame) / 1_000_000_000f, 0, 1); lastFrame = now;
        if (config.menuAppearance().opening() == MenuAppearance.Opening.INSTANT) opening.snap(closing ? 0 : 1);
        opacity = opening.step(closing ? 0 : 1, elapsed, 20);
        if (closing && opacity < .01f) { minecraft.gui.setScreen(null); return; }
        paneOpening.step(1, elapsed, 20); moduleScroll.step(moduleScrollTarget, elapsed, 22); scroll.step(scrollTarget, elapsed, 22);
        palette = new UiPalette(theme.step(config.lightTheme() ? 1 : 0, elapsed, 16), config.menuAppearance().accent().color); positionWidgets();
        var pointer = adjusted(new MouseButtonEvent(mx, my, new MouseButtonInfo(0, 0))); mx = (int)pointer.x(); my = (int)pointer.y();
        g.pose().pushMatrix(); g.pose().scale(viewport.scale, viewport.scale); g.pose().translate(0, openingOffset());
        UiPaint.shadow(g, px, py, pw, ph, 12, opacity);
        UiPaint.rounded(g, px - 1, py - 1, pw + 2, ph + 2, 13, UiPaint.alpha(palette.border, opacity));
        UiPaint.rounded(g, px, py, pw, ph, 12, UiPaint.alpha(palette.panel, opacity * (config.menuAppearance().translucent() ? .80f : 1)));
        if(selectedModule!=null&&!compact)UiPaint.rounded(g,paneX-14,py+56,paneWidth+28,ph-68,9,UiPaint.alpha(palette.inset,opacity));
        if(moduleSearch!=null){
            if(moduleSearch.isFocused())UiPaint.surface(g,px+modulesLeft()+2,searchBarTop(),moduleWidth-modulesLeft()-50,28,8,palette.field,palette.accent,opacity);
            else UiPaint.rounded(g,px+modulesLeft()+2,searchBarTop(),moduleWidth-modulesLeft()-50,28,8,UiPaint.alpha(palette.field,opacity));
        }
        g.fill(px + 18, py + 49, px + pw - 18, py + 50, UiPaint.alpha(palette.border, opacity * .55f));
        UiPaint.icon(g, UiPaint.Icon.RENDER, px + 19, py + 17, 16, palette.accentText, opacity);
        UiPaint.baseline(g, UiPaint.fit(g, Component.literal("ToolVisuals"), pw - 188, 1.05f),
                px + 45, UiPaint.textBaseline(g, py + 12, 26, 1.05f), 1.05f, palette.text, opacity);
        if (pw >= 420) SettingsSaveIndicator.draw(g,config,px+151,py+12,Math.clamp(pw-395,20,130),palette,opacity);
        if (pw >= 510 && ToolVisualsClient.openMenuKey != null) {
            String key = ToolVisualsClient.openMenuKey.matches(ToolVisualsClient.openMenuKey.getDefaultKey())
                    ? tr("ui.menu_key").getString() : ToolVisualsClient.openMenuKey.getTranslatedKeyMessage().getString();
            float w = Math.min(110, UiPaint.textWidth(g, key, .8f) + 18);
            UiPaint.rounded(g, px + pw - 151 - w, py + 14, w, 23, 6, UiPaint.alpha(palette.raised, opacity));
            UiPaint.centered(g, UiPaint.fit(g, Component.literal(key), w - 12, .8f), px + pw - 151 - w, py + 14, w, 23, .8f, palette.muted, opacity);
        }
        paint.drawButtons(g, chrome.stream().filter(slot -> slot.button.kind != TAB).toList(), mx, my, opacity);
        if (!(compact && selectedModule != null)) paint.drawModules(g, mx, my);
        if (selectedModule != null) paint.drawPane(g, mx, my, opacity * paneOpening.value());
        if (expandedChoice != null) choices.drawPopup(g, mx, my); else paint.drawHint(g, mx, my);
        g.pose().popMatrix();
    }
    MouseButtonEvent adjusted(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() / viewport.scale, event.y() / viewport.scale - openingOffset(), event.buttonInfo());
    }
    @Override public void mouseMoved(double x, double y) { var p = adjusted(new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0))); super.mouseMoved(p.x(), p.y()); }
    @Override public boolean mouseClicked(MouseButtonEvent raw, boolean twice) {
        if (closing) return true; var event = adjusted(raw);
        if (expandedChoice != null) {
            if (!choices.inPopup(event.x(), event.y())) { choices.closeChoice(); return true; }
            for (var button : List.copyOf(popup)) if (button.mouseClicked(event, twice)) return true;
            return true;
        }
        if (crosshair() && event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.x() >= paneX && event.x() < paneX + paneWidth
                && event.y() >= paint.previewTop() && event.y() < listY - 10) { crosshairPreviewStart = System.nanoTime(); return true; }
        if (selectedModule != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT && maxScroll() > 0
                && event.x() >= paneX + paneWidth - 9 && event.x() <= paneX + paneWidth + 3 && event.y() >= listY && event.y() < listBottom) {
            grabScroll((float)event.y(), false); return true;
        }
        if (maxModuleScroll() > 0 && event.x() >= px + moduleWidth - 17 && event.x() < px + moduleWidth - 5
                && event.y() >= modulesTop() + 2 && event.y() < modulesBottom()) { grabScroll((float)event.y(), true); return true; }
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && event.y() >= modulesTop() && event.y() < modulesBottom()) {
            for (var entry : moduleIds.entrySet()) {
                var button = entry.getKey();
                if (button.visible && event.x() >= button.getX() && event.x() < button.getX() + button.getWidth() + 32
                        && event.y() >= button.getY() && event.y() < button.getY() + button.getHeight()) { openSettings(entry.getValue()); return true; }
            }
        }
        if (event.y() < modulesTop() || event.y() >= modulesBottom()) modules.forEach(slot -> slot.button.visible = false);
        if (event.y() < listY || event.y() >= listBottom) rows.forEach(row -> row.visible = false);
        boolean handled = super.mouseClicked(event, twice);
         
        if (expandedChoice != null) setFocused(popup.get((int)config.value(expandedChoice)));
        else if (getFocused() != null && !children().contains(getFocused())) setFocused(null);
        positionWidgets(); return handled;
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        var event = adjusted(new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0)));
        if (expandedChoice != null) {
            if(choices.inPopup(event.x(),event.y())){popupFirst=Math.clamp(popupFirst-(int)Math.signum(vertical)*2,0,Math.max(0,popup.size()-popupRows));choices.positionChoice();}
            return true;
        }
        if (selectedModule != null && event.x() >= paneX && event.x() < paneX + paneWidth && event.y() >= listY && event.y() < listBottom) {
            scrollTarget = Math.clamp(scrollTarget - (float)vertical * 44, 0, maxScroll()); return true;
        }
        if (!(compact && selectedModule != null) && event.x() >= px + modulesLeft() && event.x() < px + moduleWidth && event.y() >= modulesTop() && event.y() < modulesBottom()) {
            moduleScrollTarget = Math.clamp(moduleScrollTarget - (float)vertical * 44, 0, maxModuleScroll()); return true;
        }
        return false;
    }
    void grabScroll(float y, boolean main) {
        float track = main ? moduleTrack() : listBottom - listY, maximum = main ? maxModuleScroll() : maxScroll();
        float value = main ? moduleScroll.value() : scroll.value(), top = main ? modulesTop() + 2 : listY;
        float thumb = Math.max(20, track * track / (track + maximum)), currentTop = top + (track - thumb) * value / maximum;
        scrollbarGrab = y >= currentTop && y < currentTop + thumb ? y - currentTop : thumb / 2;
        draggingModules = main; draggingScroll = !main; dragScroll(y);
    }
    void dragScroll(double y) {
        boolean main = draggingModules;
        float track = main ? moduleTrack() : listBottom - listY, maximum = main ? maxModuleScroll() : maxScroll();
        float thumb = Math.max(20, track * track / (track + maximum));
        float value = Math.clamp((float)(y - (main ? modulesTop() + 2 : listY) - scrollbarGrab) / Math.max(1, track - thumb) * maximum, 0, maximum);
        if (main) { moduleScrollTarget = value; moduleScroll.snap(value); } else { scrollTarget = value; scroll.snap(value); }
        positionWidgets();
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingScroll || draggingModules) { dragScroll(adjusted(event).y()); return true; }
        return super.mouseDragged(adjusted(event), dx / viewport.scale, dy / viewport.scale);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) { draggingScroll = draggingModules = false; return super.mouseReleased(adjusted(event)); }
    @Override public boolean keyPressed(KeyEvent event) {
        if (expandedChoice != null && event.key() == InputConstants.KEY_ESCAPE) { choices.closeChoice(); return true; }
        boolean typing = search != null && search.isFocused() || textSettingField != null && textSettingField.isFocused()||moduleSearch!=null&&moduleSearch.isFocused();
        if(event.key()==InputConstants.KEY_ESCAPE&&moduleSearch!=null&&moduleSearch.isFocused()&&!moduleQuery.isBlank()){moduleSearch.setValue("");return true;}
        if (ToolVisualsClient.openMenuKey != null && ToolVisualsClient.openMenuKey.matches(event)
                && (!typing || event.key() == InputConstants.KEY_RSHIFT)) { closeMenu(); return true; }
        if (textSettingField != null && textSettingField.isFocused() && event.isConfirmation()) { setFocused(null); return true; }
        if(GuiMovement.consumeKey(minecraft,event))return true;
        if (expandedChoice != null) {
            int key = event.key(), index = popup.indexOf(getFocused());
            if (index < 0) index = (int)config.value(expandedChoice);
            if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP || key == InputConstants.KEY_TAB
                    || key == InputConstants.KEY_HOME || key == InputConstants.KEY_END) {
                if (key == InputConstants.KEY_HOME) index = 0;
                else if (key == InputConstants.KEY_END) index = popup.size() - 1;
                else index = Math.floorMod(index + (key == InputConstants.KEY_UP || key == InputConstants.KEY_TAB && event.hasShiftDown() ? -1 : 1), popup.size());
                choices.revealChoice(index);setFocused(popup.get(index)); return true;
            }
            if (event.isConfirmation()) popup.get(index).keyPressed(event);
            return true;
        }
        if (event.hasControlDown() && event.key() == InputConstants.KEY_F) {
            if(moduleSearch==null){selectedModule=null;rebuildWidgets();}
            setFocused(moduleSearch);moduleSearch.setFocused(true);return true;
        }
        if (event.hasShiftDown() && event.isConfirmation())
            for (var entry : moduleIds.entrySet()) if (entry.getKey().isFocused()) { openSettings(entry.getValue()); return true; }
        if (selectedModule != null && !typing && (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN)) {
            scrollTarget = Math.clamp(scrollTarget + (event.key() == InputConstants.KEY_PAGEUP ? -1 : 1) * (listBottom - listY), 0, maxScroll()); return true;
        }
        return super.keyPressed(event);
    }
    void closeMenu() { closing = true; if (search != null) search.setFocused(false);if(moduleSearch!=null)moduleSearch.setFocused(false); if (textSettingField != null) textSettingField.setFocused(false); choices.closeChoice(); }
    @Override public void onClose() { if (expandedChoice != null) choices.closeChoice(); else if (selectedModule != null) navigation.closeSettings(); else closeMenu(); }
    @Override public boolean isPauseScreen() { return false; }
}
