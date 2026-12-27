package ru.he3hauka.toolvisuals.client.optimization.diagnostics;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;

final class FreezeDetector {
    record Event(long time, long interval, int part, long cost) {}
    private final ArrayDeque<Event> history = new ArrayDeque<>();
    private boolean ready;

    void clear() {
        history.clear();
        ready = false;
    }

    void record(long now, long interval, long[] costs) {
        if (ready && interval >= 50_000_000L) {
            int largest = -1;
            long peak = 999_999;
            for (int i = 0; i < costs.length; i++) {
                if (costs[i] <= peak) continue;
                peak = costs[i];
                largest = i;
            }
            if (history.size() >= 3) history.removeLast();
            history.addFirst(new Event(now, interval, largest, largest < 0 ? 0 : peak));
        }
        ready = true;
    }

    List<Event> recent(long now) {
        while (!history.isEmpty() && now - history.getLast().time > 15_000_000_000L) history.removeLast();
        return List.copyOf(history);
    }

    void append(List<String> rows, long now) {
        var events = recent(now);
        if (events.isEmpty()) return;
        rows.add(UiI18n.tr("toolvisuals.tune.freeze").getString() + " · CPU");
        for (var event : events) {
            String label = event.part < 0 ? UiI18n.tr("toolvisuals.tune.other").getString()
                    : PerformanceAnalyzer.Part.values()[event.part] + String.format(Locale.ROOT, " %.1f ms", event.cost / 1e6);
            rows.add(String.format(Locale.ROOT, "%.0f ms  ·  %s", event.interval / 1e6, label));
        }
    }
}
