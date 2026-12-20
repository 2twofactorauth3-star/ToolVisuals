package ru.he3hauka.toolvisuals.client.talisman;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.gui.module.ArtPanel;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;

public final class GlintStrengthScreen extends ArtPanel {
    private double value = GlintStrength.value();
    private boolean dragging, failed;

    public GlintStrengthScreen(Screen parent) {
        super(parent, Component.literal("TalismanIndicator"), 320, 176);
    }

    @Override protected void drawPanel(GuiGraphicsExtractor g, int mx, int my) {
        label(g, title.getString(), 10, 8, 300, 1.05f, palette.text);
        String current = failed ? UiI18n.tr("toolvisuals.strength.error").getString()
                : UiI18n.tr("toolvisuals.strength.value", Double.toString(value)).getString();
        label(g, current, 10, 39, 300, 1, failed ? 0xffff7581 : palette.accentText);
        float fill = (float)((value - 1.5) * 176);
        UiPaint.rounded(g, 28, 79, 264, 6, 3, palette.track);
        if (fill > 0) UiPaint.rounded(g, 28, 79, fill, 6, 3, palette.accent);
        UiPaint.rounded(g, 21 + fill, 75, 14, 14, 7, palette.text);
        label(g, "1.5×", 4, 94, 48, .85f, palette.muted);
        label(g, "2×", 92, 94, 48, .85f, palette.muted);
        label(g, "3×", 268, 94, 48, .85f, palette.muted);
        button(g, UiI18n.tr("toolvisuals.strength.reset").getString(), 22, 132, 132, false);
        button(g, UiI18n.tr("toolvisuals.graffiti.back").getString(), 166, 132, 132, true);
    }

    private void update(double x) {
        value = (15 + Math.round(Math.clamp((localX(x) - 28) / 264.0, 0, 1) * 15)) / 10.0;
        failed = false;
    }

    private void save() {
        dragging = false;
        failed = !GlintStrength.save(value);
        if (failed) value = GlintStrength.value();
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != 0) return false;
        int x = localX(event.x()), y = localY(event.y());
        if (x < 21 || x >= 300) return false;
        if (y >= 68 && y <= 96) {
            dragging = true;
            update(event.x());
        } else if (y >= 132 && y < 158) {
            if (x < 154) {
                value = 2;
                save();
            } else if (x >= 166) onClose();
        }
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return false;
        update(event.x());
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (!dragging) return false;
        save();
        return true;
    }
}
