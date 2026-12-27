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
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.OPT_FREEZE_DETECTOR;

public final class PerformanceAnalyzer {
    public enum Part {
        HUD, BetterNear, Agents, Crosshair, Cosmetics, BetterRain, KillEffects, SmartBlur, MassPvP, AnimationPreload, Recording
    }

    private static final Part[] PARTS = Part.values();
    private static final long[] totals = new long[PARTS.length];
    private static final FrameHistory frames = new FrameHistory(360);
    private static final long[] current = new long[PARTS.length];
    private static final FreezeDetector freezes = new FreezeDetector();
    private static volatile Thread owner;
    private static boolean reporting;
    private static boolean detecting;
    private static Object world;
    private static long refresh;
    private static int samples;
    private static String[] lines = {};

    public static long start() {
        return owner == Thread.currentThread() ? System.nanoTime() : 0;
    }

    public static void end(Part part, long start) {
        if (start != 0 && owner == Thread.currentThread()) {
            long cost = System.nanoTime() - start;
            if (reporting) totals[part.ordinal()] += cost;
            if (detecting) current[part.ordinal()] += cost;
        }
    }

    public static void begin(Minecraft client, long now, long interval) {
        boolean report = Optimizations.enabled(OPT_PERFORMANCE_ANALYZER);
        boolean detect = Optimizations.enabled(OPT_FREEZE_DETECTOR);
        boolean on = (report || detect) && client.level != null
                && client.player != null && !client.isPaused() && client.isWindowActive() && !ReplayScope.active();
        if (!on || world != client.level || owner != Thread.currentThread() || report != reporting || detect != detecting) {
            if (owner == null && !on) return;
            reporting = report;
            detecting = detect;
            owner = on ? Thread.currentThread() : null;
            world = on ? client.level : null;
            frames.clear();
            freezes.clear();
            Arrays.fill(current, 0);
            lines = new String[0];
            Arrays.fill(totals, 0);
            refresh = now + 500_000_000L;
            samples = 0;
            return;
        }
        if (detect) {
            if (client.gui.screen() == null && client.gui.overlay() == null
                    && !ru.he3hauka.toolvisuals.client.optimization.frame.FramePolicy.idle())
                freezes.record(now, interval, current);
            else freezes.clear();
            Arrays.fill(current, 0);
        }
        if (report) {
            frames.add(interval);
            samples++;
        }
        if (now < refresh) return;
        var rows = new ArrayList<String>();
        if (report) appendReport(rows);
        if (detect) freezes.append(rows, now);
        lines = rows.toArray(String[]::new);
        refresh = now + 500_000_000L;
    }

    private static void appendReport(ArrayList<String> rows) {
        var stats = frames.snapshot();
        if (stats.average() <= 0) return;
        rows.add(String.format(Locale.ROOT, "%.0f FPS   1%% low %.0f", 1000 / stats.average(), stats.low()));
        rows.add(String.format(Locale.ROOT, "%.2f ms   p99 %.2f", stats.average(), stats.p99()));
        rows.add(UiI18n.tr("toolvisuals.performance.time").getString());
        if (MassPvp.active()) rows.add(UiI18n.tr("toolvisuals.performance.active").getString());
        for (Part part : PARTS) {
            long cost = totals[part.ordinal()];
            if (cost > 0) rows.add(String.format(Locale.ROOT, "%s   %.3f", part, cost / (samples * 1e6)));
        }
        rows.add(UiI18n.tr("toolvisuals.tune.world").getString() + "  "
                + ru.he3hauka.toolvisuals.client.optimization.frame.WorldResolution.actual() + "%");
        Arrays.fill(totals, 0);
        samples = 0;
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
