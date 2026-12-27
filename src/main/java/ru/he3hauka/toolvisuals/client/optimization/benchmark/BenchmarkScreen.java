package ru.he3hauka.toolvisuals.client.optimization.benchmark;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.gui.module.VisualsButton;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;

import static ru.he3hauka.toolvisuals.client.ToolVisualsClient.CONFIG;
import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

public final class BenchmarkScreen extends Screen {
    private final Screen parent;
    private final List<VisualsButton> buttons = new ArrayList<>();
    private Benchmark run;
    private float scale;
    private int x;
    private int y;
    private boolean running;
    private UiPalette palette;

    public BenchmarkScreen(Screen parent) {
        super(tr("title"));
        this.parent = parent;
    }

    private static Component tr(String id) {
        return UiI18n.tr("toolvisuals.tune." + id);
    }

    @Override protected void init() {
        KeyMapping.releaseAll();
        buttons.clear();
        scale = Math.min(Math.min(width / 660f, height / 320f), 1.65f / minecraft.getWindow().getGuiScale());
        x = Math.round(width / scale / 2) - 320;
        y = Math.round(height / scale / 2) - 150;
        palette = new UiPalette(CONFIG.lightTheme() ? 1 : 0);
        running = Benchmark.running();
        if (running) {
            button(190, "cancel", this::onClose, false);
        } else if (run != null && run.after != null) {
            if (!run.changes.isEmpty()) button(26, run.applied ? "undo" : "apply", () -> {
                run.apply(run.applied);
                rebuildWidgets();
            }, true);
            button(354, run.applied ? "back" : "keep", this::onClose, false);
        } else {
            button(26, "start", () -> {
                if (!Benchmark.allowed(minecraft)) return;
                run = new Benchmark(this, minecraft);
                rebuildWidgets();
            }, true);
            button(354, "back", this::onClose, false);
        }
    }

    private void button(int dx, String key, Runnable action, boolean primary) {
        var label = tr(key);
        buttons.add(addWidget(new VisualsButton(x + dx, y + 244, 260, 34, label,
                primary ? CHIP : GHOST, null, label, action, null)));
    }

    @Override public void tick() {
        if (running != Benchmark.running()) rebuildWidgets();
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        if (!running) g.fill(0, 0, width, height, 0x90070910);
    }

    private void line(GuiGraphicsExtractor g, String text, int dy, int color) {
        float size = Math.min(.9f, 580f / Math.max(1, UiPaint.textWidth(g, text, 1)));
        UiPaint.centered(g, text, x + 24, y + dy, 592, 22, size, color, 1);
    }

    private void result(GuiGraphicsExtractor g, TuningPlan data, String key, int dy) {
        UiPaint.rounded(g, x + 24, y + dy - 4, 592, 30, 7, palette.raised);
        line(g, String.format(Locale.ROOT, "%s    %.1f FPS    1%% low %.1f    %.2f ms    p99 %.2f ms",
                tr(key).getString(), data.fps(), data.low(), data.average(), data.p99()), dy, palette.text);
    }

    private void content(GuiGraphicsExtractor g) {
        if (running) {
            line(g, tr(run.before == null ? "before" : "after").getString() + "  ·  "
                    + tr(run.stage()).getString() + "  " + (int)(100 * run.progress()) + "%", 110, palette.text);
            UiPaint.rounded(g, x + 70, y + 151, 500, 7, 3, palette.track);
            if (run.progress() > .015f) UiPaint.rounded(g, x + 70, y + 151, 500 * run.progress(), 7, 3, palette.accent);
        } else if (run != null && run.after != null) {
            result(g, run.before, "before", 56);
            result(g, run.after, "after", 93);
            String key = run.applied ? "saved" : run.changes.isEmpty() ? "same" : run.after.improves(run.before) ? "yes" : "no";
            line(g, tr(key).getString(), 131, palette.text);
            var changes = run.changes.keySet().stream().map(k -> k.label().getString()).toList();
            for (int i = 0; i < changes.size(); i += 2)
                line(g, String.join("   ·   ", changes.subList(i, Math.min(i + 2, changes.size()))), 161 + i * 11, palette.muted);
        } else {
            line(g, tr("hint").getString(), 75, palette.text);
            line(g, tr("hint2").getString(), 111, palette.muted);
            line(g, tr("hint3").getString(), 147, palette.muted);
            if (!Benchmark.allowed(minecraft)) line(g, tr("disabled").getString(), 196, palette.accent);
            else if (run != null) line(g, tr("stop").getString(), 196, palette.accent);
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        UiPaint.rounded(g, x, y, 640, 300, 14, palette.panel);
        UiPaint.text(g, getTitle(), x + 24, y + 17, 1.15f, palette.text, 1);
        content(g);
        for (var button : buttons) {
            button.frame(palette, 1, 1 / 60f);
            button.extractRenderState(g, Math.round(mx / scale), Math.round(my / scale), partial);
        }
        g.pose().popMatrix();
    }

    private MouseButtonEvent adjusted(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() / scale, event.y() / scale, event.buttonInfo());
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return super.mouseClicked(adjusted(event), twice);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        return super.mouseReleased(adjusted(event));
    }

    @Override public void removed() {
        if (run != null) run.stop();
        super.removed();
    }

    @Override public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override public boolean isPauseScreen() {
        return false;
    }
}
