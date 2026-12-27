package ru.he3hauka.toolvisuals.client.replay.video;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

final class ClipSession {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS");
    private final ArrayBlockingQueue<Frame> free = new ArrayBlockingQueue<>(4);
    private final ArrayBlockingQueue<Frame> ready = new ArrayBlockingQueue<>(4);
    private final ClipFormat format;
    private final Thread worker;
    private volatile long start;
    private volatile long end = -1;
    private volatile Throwable failure;
    private long scheduled = -1;
    private volatile long dropped;
    private final boolean optimize = ru.he3hauka.toolvisuals.client.optimization.Optimizations.enabled(
            ru.he3hauka.toolvisuals.client.module.VisualSetting.OPT_RECORDING);

    boolean optimized() {
        return optimize;
    }

    long dropped() {
        return dropped;
    }

    ClipSession(ClipFormat format, Path directory, BiConsumer<Path, Throwable> finished) {
        this.format = format;
        for (int i = 0; i < 4; i++) free.add(new Frame());
        worker = new Thread(() -> record(directory, finished), "ToolVisuals MP4");
        worker.setDaemon(true);
        worker.start();
    }

    void stop() {
        if (end < 0) end = format.frame(elapsed()) + 1;
    }

    boolean stopping() {
        return end >= 0;
    }

    long elapsed() {
        long origin = start;
        return origin == 0 ? 0 : System.nanoTime() - origin;
    }

    void shutdown() {
        stop();
        try {
            worker.join(10000);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }

    Frame request(int width, int height) {
        if (start == 0 || stopping() || width <= 0 || height <= 0) return null;
        long index = format.frame(elapsed());
        if (index <= scheduled) return null;
        if ((long) width * height > 16777216) {
            fail(new IOException("Capture exceeds pixel limit"));
            return null;
        }
        var frame = free.poll();
        if (frame == null) return null;
        frame.index = scheduled = index;
        frame.width = width;
        frame.height = height;
        return frame;
    }

    void fail(Throwable error) {
        failure = error;
        stop();
    }

    final class Frame {
        private long index;
        private int width;
        private int height;
        private ByteBuffer rgba;

        boolean pool() {
            return optimize && !stopping();
        }

        void submit(ByteBuffer pixels) {
            int size = width * height * 4;
            if (rgba == null || rgba.capacity() < size) rgba = ByteBuffer.allocateDirect(size);
            rgba.clear().put(pixels.slice(pixels.position(), size)).flip();
            ready.add(this);
        }

        void reject(Throwable error) {
            fail(error);
        }
    }

    private void record(Path directory, BiConsumer<Path, Throwable> finished) {
        Path saved = null;
        Path temp = null;
        Throwable error = null;
        try {
            Files.createDirectories(directory);
            String name = "Clip-" + DATE.format(LocalDateTime.now());
            temp = Files.createTempFile(directory, ".recording-", ".mp4");
            try (var encoder = new WindowsVideo(temp, format)) {
                encode(encoder);
            }
            saved = Files.move(temp, directory.resolve(name + ".mp4"));
            if (failure != null) error = failure;
        } catch (Exception | LinkageError problem) {
            error = failure == null ? problem : failure;
            try {
                if (temp != null && Files.exists(temp) && Files.size(temp) == 0) Files.delete(temp);
            } catch (IOException cleanup) {
                error.addSuppressed(cleanup);
            }
        } finally {
            stop();
            finished.accept(saved, error);
        }
    }

    private void encode(VideoEncoder encoder) throws IOException, InterruptedException {
        start = System.nanoTime();
        Frame current = null;
        while (true) {
            var next = ready.poll(stopping() ? 100 : 25, TimeUnit.MILLISECONDS);
            if (next == null) {
                if (!stopping() && current == null && elapsed() > 10_000_000_000L)
                    throw new IOException("Timed out waiting for the first frame");
                if (stopping() && free.size() + (current == null ? 0 : 1) == 4) break;
                if (stopping() && format.frame(elapsed()) > end + format.fps()) break;
                continue;
            }
            if (current != null) {
                if (next.index <= current.index) {
                    free.add(next);
                    continue;
                }
                write(encoder, current, next.index);
                free.add(current);
            } else next.index = 0;
            current = next;
        }
        if (current == null) throw new IOException("No video frames received");
        write(encoder, current, end);
    }

    private void write(VideoEncoder encoder, Frame frame, long until) throws IOException {
        long span = Math.max(1, until - frame.index);
        dropped += span - 1;
        encoder.write(frame.rgba, frame.width, frame.height, frame.index, span);
    }
}
