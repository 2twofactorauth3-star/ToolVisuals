package ru.he3hauka.toolvisuals.client.optimization.benchmark;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.optimization.Optimizations;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.FrameHistory;
import ru.he3hauka.toolvisuals.client.optimization.frame.FrameMonitor;
import ru.he3hauka.toolvisuals.client.optimization.frame.WorldResolution;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.client.replay.video.ClipRecorder;

import static ru.he3hauka.toolvisuals.client.ToolVisualsClient.CONFIG;
import static ru.he3hauka.toolvisuals.client.module.VisualModule.OPTIMIZATION;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class Benchmark {
    private static Benchmark active;
    private static final long WARM = 4_000_000_000L;
    private static final long TOTAL = WARM + 8_000_000_000L;
    private final FrameHistory frames = new FrameHistory(32768);
    private final Map<VisualSetting, Double> previous = new EnumMap<>(VisualSetting.class);
    private final BenchmarkScreen owner;
    private final Object world;
    private final Vec3 position;
    private final float pitch;
    private final float yaw;
    private final int width;
    private final int height;
    private long started;
    private long elapsed;
    private boolean sampling;
    Map<VisualSetting, Double> changes = Map.of();
    TuningPlan before;
    TuningPlan after;
    boolean applied;

    Benchmark(BenchmarkScreen owner, Minecraft client) {
        this.owner = owner;
        world = client.level;
        position = client.player.position();
        pitch = client.player.getXRot();
        yaw = client.player.getYRot();
        width = client.getWindow().getWidth();
        height = client.getWindow().getHeight();
        active = this;
        FrameMonitor.resetSample();
    }

    public static boolean running() {
        return active != null;
    }

    public static boolean trial(VisualSetting setting) {
        return active != null && active.changes.containsKey(setting);
    }

    static boolean allowed(Minecraft client) {
        return CONFIG.active(OPTIMIZATION) && client.level != null && client.player != null
                && client.player.isAlive() && !ReplayScope.active() && !ClipRecorder.recording()
                && client.isWindowActive() && client.gui.overlay() == null && !client.isPaused();
    }

    private boolean sameView(Minecraft client) {
        return client.gui.screen() == owner && allowed(client) && world == client.level
                && position.distanceToSqr(client.player.position()) < .04
                && Math.abs(pitch - client.player.getXRot()) < 1 && Math.abs(yaw - client.player.getYRot()) < 1
                && client.getWindow().getWidth() == width && client.getWindow().getHeight() == height;
    }

    public static void frame(Minecraft client, long now, long interval) {
        var run = active;
        if (run == null) return;
        if (!run.sameView(client)) run.stop();
        else run.sample(now, interval);
    }

    private void sample(long now, long interval) {
        if (started == 0) started = now;
        elapsed = now - started;
        if (elapsed < WARM) return;
        if (sampling) frames.add(interval);
        sampling = true;
        if (elapsed < TOTAL) return;
        var stats = frames.snapshot();
        if (stats.milliseconds().length < 16) {
            stop();
            return;
        }
        if (before == null) {
            before = TuningPlan.measure(stats);
            changes = before.propose(FrameMonitor.target(), (int) CONFIG.value(OPT_PRIORITY), WorldResolution.supported());
            changes.keySet().removeIf(key -> !CONFIG.available(key) || CONFIG.flag(key));
            for (var key : changes.keySet()) previous.put(key, CONFIG.value(key));
            frames.clear();
            sampling = false;
            elapsed = started = 0;
            FrameMonitor.resetSample();
        } else {
            after = TuningPlan.measure(stats);
            stop();
        }
    }

    void stop() {
        if (active == this) {
            active = null;
            FrameMonitor.resetSample();
        }
    }

    void apply(boolean undo) {
        if (!CONFIG.active(OPTIMIZATION) || after == null || applied != undo
                || !changes.keySet().stream().allMatch(CONFIG::available)) return;
        CONFIG.setValues(undo ? previous : changes, null);
        Optimizations.update(CONFIG);
        applied = !undo;
    }

    float progress() {
        return (float) elapsed / TOTAL;
    }

    String stage() {
        return elapsed < WARM ? "warm" : "measure";
    }
}
