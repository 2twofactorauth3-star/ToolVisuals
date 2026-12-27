package ru.he3hauka.toolvisuals.client.optimization.frame;

import net.minecraft.client.Minecraft;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.optimization.Optimizations;
import ru.he3hauka.toolvisuals.client.optimization.benchmark.Benchmark;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.client.replay.video.ClipRecorder;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class FramePolicy {
    private static long input = System.nanoTime();
    private static boolean idle;
    private static int priority;
    private static int pressure;
    private static boolean adaptive;

    public static boolean enabled(VisualSetting setting) {
        return Optimizations.enabled(setting) || Benchmark.trial(setting);
    }

    public static void activity() {
        input = System.nanoTime();
        idle = false;
    }

    public static int limit(int original) {
        return idle && Optimizations.enabled(OPT_AFK) && !ClipRecorder.recording()
                ? Math.min(original, 20) : original;
    }

    public static boolean idle() {
        return idle;
    }

    static void update(Minecraft client, long now, boolean playing, int level) {
        if (client.level == null || client.player == null || ClipRecorder.recording()
                || ReplayScope.active() || Benchmark.running()) activity();
        idle = Optimizations.enabled(OPT_AFK) && client.level != null && client.player != null
                && !ClipRecorder.recording() && !ReplayScope.active() && !Benchmark.running()
                && (!client.isWindowActive() || now - input >= 60_000_000_000L);
        adaptive = ToolVisualsClient.CONFIG.flag(OPT_ADAPTIVE_QUALITY) || Benchmark.trial(OPT_ADAPTIVE_QUALITY);
        priority = (int) ToolVisualsClient.CONFIG.value(OPT_PRIORITY);
        pressure = playing && !ReplayScope.active() ? level : 0;
    }

    public static int load() {
        if (idle) return 2;
        if (pressure == 0) return 0;
        return priority == 1 ? pressure - 1 : priority == 2 ? 2 : pressure;
    }

    public static int percent(int level, int mode) {
        if (level == 0) return 100;
        return switch (mode) {
            case 1 -> level == 1 ? 100 : 90;
            case 2 -> level == 1 ? 80 : 65;
            default -> level == 1 ? 90 : 75;
        };
    }

    public static int scale() {
        if (idle || !enabled(OPT_DYNAMIC_RESOLUTION) || ReplayScope.active()) return 100;
        return percent(pressure, priority);
    }

    public static int weather(int count) {
        if (!enabled(OPT_SMART_WEATHER) || count <= 0) return count;
        return Math.max(1, count >> load());
    }

    public static int detail() {
        return adaptive || idle ? load() : 0;
    }

    public static double distance(double configured) {
        return switch (detail()) {
            case 2 -> Math.min(configured, 12);
            case 1 -> Math.min(configured, 20);
            default -> configured;
        };
    }
}
