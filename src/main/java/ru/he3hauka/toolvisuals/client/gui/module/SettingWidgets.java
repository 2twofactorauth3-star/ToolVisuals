package ru.he3hauka.toolvisuals.client.gui.module;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import ru.he3hauka.toolvisuals.client.chat.reply.ReplyPresets;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.config.color.ColorStyle;
import ru.he3hauka.toolvisuals.client.gui.color.ColorEditorScreen;
import ru.he3hauka.toolvisuals.client.gui.render.UiFont;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

final class SettingWidgets {
    private final VisualsScreen ui;

    SettingWidgets(VisualsScreen ui) {
        this.ui = ui;
    }

    final class SettingTextField extends EditBox {
        private final VisualSetting reply;
        SettingTextField(VisualSetting reply) {
            super(UiFont.get(), 0, 0, ui.paneWidth-24, 54, ui.tr(reply == null ? "setting.protected_name" : "autogg.field"));
            this.reply = reply;
            setBordered(false);
            setTextShadow(false);
            if (reply == null) {
                setMaxLength(32);
                setValue(ui.config.protectedName());
                setResponder(ui.config::setProtectedName);
            } else {
                boolean win = reply == VisualSetting.AUTO_WIN_PRESET;
                setMaxLength(ReplyPresets.MAX_LENGTH);
                setValue(ui.config.autoReply(win));
                setResponder(text -> ui.config.setAutoReply(win, ReplyPresets.valid(text) ? text : ""));
            }
        }
        @Override public void extractWidgetRenderState(GuiGraphicsExtractor g,int mx,int my,float partial) {
            float alpha = ui.opacity * ui.paneOpening.value();
            boolean invalid = reply != null && !ReplyPresets.valid(getValue());
            Component label = invalid ? ui.tr("autogg.invalid") : reply == null || getValue().isBlank()
                    ? getMessage() : ui.choices.replyHint(reply, ReplyPresets.CUSTOM);
            float size = reply == null ? .9f : .76f;
            UiPaint.baseline(g,UiPaint.fit(g,label,getWidth(),size),getX(),
                    UiPaint.textBaseline(g,getY(),22,size),size,invalid ? 0xffff7581 : reply == null ? ui.palette.text : ui.palette.accentText,alpha);
            UiPaint.rounded(g,getX()-8,getY()+24,getWidth()+16,30,6,UiPaint.alpha(isFocused()?ui.palette.hover:ui.palette.field,alpha));
            if (getValue().isEmpty() && !isFocused()) {
                String placeholder = reply == null ? "ToolVisuals" : "! GG, {player}!";
                UiPaint.baseline(g,placeholder,getX(),UiPaint.textBaseline(g,getY()+24,30,1),1,ui.palette.muted,alpha);return;
            }
            setTextColor(UiPaint.alpha(ui.palette.text,alpha));setAlpha(alpha);
            g.pose().pushMatrix();g.pose().translate(0,UiFont.centeredTextOffset(getHeight())+12);
            super.extractWidgetRenderState(g,mx,my,partial);g.pose().popMatrix();
        }
    }

    final class ColorButton extends VisualsButton {
        private final VisualSetting setting;
        ColorButton(VisualSetting setting){super(0,0,ui.paneWidth-8,50,setting.label(),GHOST,null,Component.empty(),()->{},null);this.setting=setting;}
        @Override public void onPress(InputWithModifiers input){ui.client().gui.setScreen(new ColorEditorScreen(ui,setting.label(),ui.config.colorStyle(setting),style->ui.config.setColorStyle(setting,style),setting==VisualSetting.CROSSHAIR_COLOR&&(ui.config.value(VisualSetting.CROSSHAIR_STYLE)==0||ui.config.value(VisualSetting.CROSSHAIR_STYLE)==3)));}
        @Override public void onClick(MouseButtonEvent e,boolean twice){if(setting==VisualSetting.SKY_TINT&&e.x()>getX()+getWidth()-40){ui.config.setSkyTintEnabled(ui.config.value(setting)==0);return;}super.onClick(e,twice);}
        @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float partial){
            isHovered=UiPaint.hovered(g,this,mx,my);float alpha=ui.opacity*ui.paneOpening.value();int reserve=setting==VisualSetting.SKY_TINT?44:0;
            UiPaint.baseline(g,UiPaint.fit(g,setting.label(),getWidth()-16-reserve,.9f),getX()+8,UiPaint.textBaseline(g,getY(),23,.9f),.9f,ui.palette.text,alpha);
            var style=ui.config.colorStyle(setting);int w=getWidth()-16-reserve;
            UiPaint.rounded(g,getX()+7,getY()+26,w+2,23,6,UiPaint.alpha(isHovered()?ui.palette.accent:ui.palette.border,alpha));
            for(int i=0;i<w;i+=2)g.fill(getX()+8+i,getY()+28,getX()+8+Math.min(w,i+2),getY()+47,UiPaint.alpha(0xff000000|style.sample(ColorStyle.clock(),i/(double)Math.max(1,w-1)),alpha));
            if(setting==VisualSetting.SKY_TINT)UiPaint.toggle(g,getX()+getWidth()-34,getY()+28,ui.config.value(setting)>0?1:0,ui.palette,alpha);
        }
    }
    final class ChoiceButton extends VisualsButton {
        private final VisualSetting setting;
        ChoiceButton(VisualSetting setting) {
            super(0, 0, ui.paneWidth - 8, 50, setting.label(), GHOST, null, Component.empty(), () -> {}, null); this.setting = setting;
        }
        @Override public void onPress(InputWithModifiers input) { ui.choices.showChoice(setting, this); }
        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
            isHovered = UiPaint.hovered(g, this, mx, my);
            float alpha = ui.opacity * ui.paneOpening.value(); String value = setting.formatted(ui.config.value(setting)).getString();
            float valueWidth = Math.min(getWidth() - 20, UiPaint.textWidth(g, value, .85f) + 32);
            UiPaint.baseline(g, UiPaint.fit(g, setting.label(), getWidth() - 16, .9f), getX() + 8,
                    UiPaint.textBaseline(g, getY(), 23, .9f), .9f, ui.palette.text, alpha);
            UiPaint.rounded(g, getX() + 8, getY() + 26, valueWidth, 23, 5,
                    UiPaint.alpha(isHoveredOrFocused() || ui.expandedChoice == setting ? ui.palette.hover : ui.palette.field, alpha));
            UiPaint.baseline(g, value, getX() + 17, UiPaint.textBaseline(g, getY() + 26, 23, .85f), .85f, ui.palette.accentText, alpha);
            g.pose().pushMatrix(); g.pose().translate(getX() + 8 + valueWidth - 13, getY() + 37.5f); g.pose().rotate((float)Math.PI / 2);
            UiPaint.icon(g, UiPaint.Icon.ARROW, -5, -5, 10, ui.palette.muted, alpha); g.pose().popMatrix();
        }
        @Override protected MutableComponent createNarrationMessage() { return setting.label().copy().append(": ").append(setting.formatted(ui.config.value(setting))); }
    }
    final class SettingSlider extends AbstractSliderButton {
        private final VisualSetting setting;
        SettingSlider(VisualSetting setting) {
            super(0, 0, ui.paneWidth - 8, 50, setting.label(), setting.sliderPosition(ui.config.value(setting))); this.setting = setting; updateMessage();
        }
        @Override protected void updateMessage() { if (setting != null) setMessage(setting.label().copy().append(": ").append(setting.formatted(ui.config.value(setting)))); }
        @Override protected void applyValue() { ui.config.setValue(setting, setting.min + value * (setting.max - setting.min)); updateMessage(); }
        @Override public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
            float alpha = ui.opacity * ui.paneOpening.value(), baseline = UiPaint.textBaseline(g, getY(), 24, .9f);
            String text = setting.formatted(ui.config.value(setting)).getString(); float valueWidth = UiPaint.textWidth(g, text, .9f);
            UiPaint.baseline(g, UiPaint.fit(g, setting.label(), getWidth() - valueWidth - 30, .9f), getX() + 8, baseline, .9f, ui.palette.text, alpha);
            UiPaint.baseline(g, text, getX() + getWidth() - 8 - valueWidth, baseline, .9f, ui.palette.accentText, alpha);
            float left = getX() + 8, length = getWidth() - 16;
            float progress = (float)setting.sliderPosition(ui.config.value(setting));
            UiPaint.rounded(g, left, getY() + 37, length, 3, 1.5f, UiPaint.alpha(ui.palette.track, alpha));
            UiPaint.rounded(g, left, getY() + 37, length * progress, 3, 1.5f, UiPaint.alpha(ui.palette.accent, alpha));
            UiPaint.rounded(g, left + length * progress - 4.5f, getY() + 34, 9, 9, 4.5f, UiPaint.alpha(ui.palette.text, alpha));
        }
    }
}
