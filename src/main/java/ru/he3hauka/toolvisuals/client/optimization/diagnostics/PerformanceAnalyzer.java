package ru.he3hauka.toolvisuals.client.optimization.diagnostics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.client.optimization.MassPvp;
import ru.he3hauka.toolvisuals.client.optimization.Optimizations;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.OPT_PERFORMANCE_ANALYZER;

public final class PerformanceAnalyzer {
    public enum Part {
        HUD, BetterNear, Agents, Crosshair, Cosmetics, BetterRain, KillEffects, SmartBlur, MassPvP, AnimationPreload
    }

    private static final Part[] PARTS = Part.values();
    private static final long[] totals = new long[PARTS.length];
    private static final FrameHistory frames = new FrameHistory(360);
    private static volatile Thread owner;
    private static Object world;
    private static long refresh;
    private static int samples;
    private static String[] lines = {};

    public static long start() {
        return owner == Thread.currentThread() ? System.nanoTime() : 0;
    }

    public static void end(Part part, long start) {
        if (start != 0 && owner == Thread.currentThread()) totals[part.ordinal()] += System.nanoTime() - start;
    }

    public static void begin(Minecraft client, long now, long interval) {
        boolean on = Optimizations.enabled(OPT_PERFORMANCE_ANALYZER) && client.level != null
                && client.player != null && !client.isPaused() && client.isWindowActive() && !ReplayScope.active();
        if (!on || world != client.level || owner != Thread.currentThread()) {
            if (owner == null && !on) return;
            owner = on ? Thread.currentThread() : null;
            world = on ? client.level : null;
            frames.clear();
            lines = new String[0];
            Arrays.fill(totals, 0);
            refresh = now + 500_000_000L;
            samples = 0;
            return;
        }
        frames.add(interval);
        samples++;
        if (now < refresh) return;
        var stats = frames.snapshot();
        if (stats.average() <= 0) return;
        var rows = new ArrayList<String>();
        rows.add(String.format(Locale.ROOT, "%.0f FPS   1%% low %.0f", 1000 / stats.average(), low(stats.milliseconds())));
        rows.add(String.format(Locale.ROOT, "%.2f ms   p99 %.2f", stats.average(), stats.p99()));
        rows.add(UiI18n.tr("toolvisuals.performance.time").getString());
        if (MassPvp.active()) rows.add(UiI18n.tr("toolvisuals.performance.active").getString());
        for (Part part : PARTS) {
            long cost = totals[part.ordinal()];
            if (cost > 0) rows.add(String.format(Locale.ROOT, "%s   %.3f", part, cost / (samples * 1e6)));
        }
        lines = rows.toArray(String[]::new);
        Arrays.fill(totals, 0);
        samples = 0;
        refresh = now + 500_000_000L;
    }

    static double low(double[] values) {
        if (values.length == 0) return 0;
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        int count = (values.length + 99) / 100;
        double sum = 0;
        for (int i = 0; i < count; i++) sum += sorted[sorted.length - 1 - i];
        return sum > 0 ? 1000 * count / sum : 0;
    }

    public static void draw(GuiGraphicsExtractor g) {
        if (owner == null || lines.length == 0) return;
        var client = Minecraft.getInstance();
        if (client.gui.hud.isHidden()
                || client.gui.screen() != null || NoRender.hides(RenderOption.ALL_HUD)) return;
        int height = lines.length * 17 + 14;
        float scale = Math.min(Math.min((g.guiWidth() - 10) / 224f, (g.guiHeight() - 16f) / height),
                1.65f / client.getWindow().getGuiScale());
        if (scale <= 0) return;
        g.pose().pushMatrix();
        g.pose().translate(5, (g.guiHeight() - height * scale) / 2);
        g.pose().scale(scale, scale);
        UiPaint.rounded(g, 0, 0, 224, height, 9, 0xe1111424);
        for (int i = 0; i < lines.length; i++) {
            int color = i == 0 ? 0xff79e5a0 : i == 2 ? 0xffb49aff : 0xffe6ecff;
            UiPaint.baseline(g, lines[i], 10, 19 + i * 17, .78f, color, 1);
        }
        g.pose().popMatrix();
    }
}
