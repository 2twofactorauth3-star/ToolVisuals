package ru.he3hauka.toolvisuals.client.gui.module;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.chat.reply.ReplyPresets;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

final class SettingChoices {
    private final VisualsScreen ui;

    SettingChoices(VisualsScreen ui) {
        this.ui = ui;
    }

    static boolean replySetting(VisualSetting setting) {
        return setting == VisualSetting.AUTO_WIN_PRESET || setting == VisualSetting.AUTO_LOSE_PRESET;
    }
    Component replyHint(VisualSetting setting, int preset) {
        if (!replySetting(setting)) return Component.empty();
        boolean win = setting == VisualSetting.AUTO_WIN_PRESET;
        String preview = ReplyPresets.message(win, preset, "Player", ui.config.autoReply(win));
        return preview == null ? ui.tr("autogg.empty") : Component.literal(preview);
    }
    void showChoice(VisualSetting setting, AbstractWidget anchor) {
        if (ui.expandedChoice == setting) { closeChoice(); return; }
        closeChoice(); ui.expandedChoice = setting; ui.popupWidth = ui.paneWidth - 4;
        ui.popupRows=Math.min(setting.choices.length,Math.max(1,Math.min(8,(ui.ph-90)/30)));ui.popupHeight=ui.popupRows*30+10;
        ui.popupFirst=Math.clamp((int)ui.config.value(setting)-ui.popupRows/2,0,Math.max(0,setting.choices.length-ui.popupRows));
        ui.popupX = ui.paneX; ui.popupY = Math.clamp(anchor.getY() + anchor.getHeight() - 1, ui.py + 56, Math.max(ui.py + 56, ui.py + ui.ph - ui.popupHeight - 12));
        for (int i = 0; i < setting.choices.length; i++) {
            int index = i;
            ui.popup.add(ui.register(new VisualsButton(ui.popupX + 5, ui.popupY + 5 + i * 30, ui.popupWidth - 10, 30,
                    setting.formatted(i), MENU, null, replyHint(setting, i), () -> {
                        ui.config.setValue(setting, index); closeChoice(); if (replySetting(setting) || ui.crosshair() || setting == VisualSetting.FREE_LOOK_MODE||setting==VisualSetting.ZOOM_RANGE_MODE||setting==VisualSetting.DROP_MODE) ui.settings.refreshCrosshairRows();
                    }, () -> (int)ui.config.value(setting) == index)));
        }
        positionChoice();
        ui.setFocused(ui.popup.get(Math.clamp((int)ui.config.value(setting), 0, ui.popup.size() - 1)));
    }
    void positionChoice(){
        for(int index=0;index<ui.popup.size();index++){
            var button=ui.popup.get(index);button.setY(ui.popupY+5+(index-ui.popupFirst)*30);
            button.visible=index>=ui.popupFirst&&index<ui.popupFirst+ui.popupRows;
        }
    }
    void revealChoice(int index){
        if(index<ui.popupFirst)ui.popupFirst=index;
        else if(index>=ui.popupFirst+ui.popupRows)ui.popupFirst=index-ui.popupRows+1;
        positionChoice();
    }
    void closeChoice() {
        if (ui.popup.contains(ui.getFocused())) ui.setFocused(null);
        ui.popup.forEach(ui::discard); ui.popup.clear(); ui.expandedChoice = null;
    }
    boolean inPopup(double x, double y) { return x >= ui.popupX && x < ui.popupX + ui.popupWidth && y >= ui.popupY && y < ui.popupY + ui.popupHeight; }
    void drawPopup(GuiGraphicsExtractor g, int mx, int my) {
        g.nextStratum(); UiPaint.shadow(g, ui.popupX, ui.popupY, ui.popupWidth, ui.popupHeight, 8, ui.opacity);
        UiPaint.rounded(g, ui.popupX - 1, ui.popupY - 1, ui.popupWidth + 2, ui.popupHeight + 2, 9, ui.palette.border);
        UiPaint.rounded(g, ui.popupX, ui.popupY, ui.popupWidth, ui.popupHeight, 8, ui.palette.raised);
        g.enableScissor(ui.popupX,ui.popupY+4,ui.popupX+ui.popupWidth,ui.popupY+ui.popupHeight-4);
        for (var button : ui.popup) { button.frame(ui.palette, ui.opacity, ui.elapsed); button.extractRenderState(g, mx, my, 0); }
        g.disableScissor();
        if(ui.popup.size()>ui.popupRows){float track=ui.popupHeight-10,thumb=Math.max(12,track*ui.popupRows/ui.popup.size());float top=ui.popupY+5+(track-thumb)*ui.popupFirst/(ui.popup.size()-ui.popupRows);UiPaint.rounded(g,ui.popupX+ui.popupWidth-4,top,2,thumb,1,UiPaint.alpha(ui.palette.muted,ui.opacity));}
    }
}
