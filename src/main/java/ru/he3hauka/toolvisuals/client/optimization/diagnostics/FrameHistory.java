package ru.he3hauka.toolvisuals.client.optimization.diagnostics;

import java.util.Arrays;
import ru.he3hauka.toolvisuals.client.optimization.frame.FrameCore;

public final class FrameHistory {
    public record Snapshot(double[] milliseconds, double average, double p95, double p99, double maximum,
                           int over25, int over50, double low) {}

    private final double[] samples;
    private int cursor;
    private int size;

    public FrameHistory(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException();
        samples = new double[capacity];
    }

    public synchronized void add(long nanos) {
        if (nanos <= 0) return;
        samples[cursor] = nanos / 1e6;
        cursor = (cursor + 1) % samples.length;
        size = Math.min(size + 1, samples.length);
    }

    public synchronized void clear() {
        cursor = size = 0;
    }

    private synchronized double[] ordered() {
        if (size < samples.length) return Arrays.copyOf(samples, size);
        double[] values = new double[size];
        int tail = size - cursor;
        System.arraycopy(samples, cursor, values, 0, tail);
        System.arraycopy(samples, 0, values, tail, cursor);
        return values;
    }

    public Snapshot snapshot() {
        double[] values = ordered();
        if (values.length == 0) return new Snapshot(values, 0, 0, 0, 0, 0, 0, 0);
        double[] report = FrameCore.summarize(values);
        if (report != null) return new Snapshot(values, report[0], report[1], report[2],
                report[3], (int) report[4], (int) report[5], report[6]);
        double total = 0;
        int over25 = 0;
        int over50 = 0;
        for (double value : values) {
            total += value;
            if (value > 25) over25++;
            if (value > 50) over50++;
        }
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        int n = sorted.length;
        return new Snapshot(values, total / n, sorted[(int)Math.ceil(n * .95) - 1],
                sorted[(int)Math.ceil(n * .99) - 1], sorted[n - 1], over25, over50, low(sorted));
    }

    static double low(double[] sorted) {
        int count = (sorted.length + 99) / 100;
        double sum = 0;
        for (int i = 0; i < count; i++) sum += sorted[sorted.length - 1 - i];
        return sum > 0 ? 1000 * count / sum : 0;
    }
}
