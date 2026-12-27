package ru.he3hauka.toolvisuals.client.optimization.benchmark;

import java.util.EnumMap;
import java.util.Map;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.FrameHistory;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

record TuningPlan(double fps, double low, double average, double p99) {
    static TuningPlan measure(FrameHistory.Snapshot stats) {
        return new TuningPlan(1000 / stats.average(), stats.low(),
                stats.average(), stats.p99());
    }

    boolean improves(TuningPlan base) {
        return (fps > base.fps * 1.03 && low >= base.low * .95
                || low > base.low * 1.08 && fps >= base.fps * .98) && p99 <= base.p99 * 1.08;
    }

    Map<VisualSetting, Double> propose(int target, int priority, boolean scaling) {
        var changes = new EnumMap<VisualSetting, Double>(VisualSetting.class);
        if (fps >= target * .97 && low >= target * .75) return changes;
        changes.put(OPT_ADAPTIVE_QUALITY, 1d);
        changes.put(OPT_SMART_LIQUIDS, 1d);
        changes.put(OPT_SMART_WEATHER, 1d);
        if (priority != 1) {
            changes.put(OPT_SMART_COSMETICS, 1d);
            if (fps < target * .85 || low < target * .6) changes.put(OPT_SMART_TEXTURES, 1d);
            if (scaling && fps < target * .85) changes.put(OPT_DYNAMIC_RESOLUTION, 1d);
        }
        return changes;
    }
}
