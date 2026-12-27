package ru.he3hauka.toolvisuals.client.replay.video;

public record ClipFormat(int width, int height, int fps) {
    public static ClipFormat select(int resolution, int fps) {
        int height = switch (resolution) {
            case 0 -> 480;
            case 1 -> 720;
            case 3 -> 1440;
            case 4 -> 2160;
            default -> 1080;
        };
        return new ClipFormat(height == 480 ? 854 : height * 16 / 9, height, Math.clamp(fps, 30, 60));
    }

    int bitrate() {
        return (int)Math.clamp(Math.round(width * (double)height * fps * .15), 4_000_000, 72_000_000);
    }

    long timestamp(long index) {
        return index * 10_000_000L / fps;
    }

    long frame(long elapsedNanos) {
        return Math.max(0, elapsedNanos) * fps / 1_000_000_000;
    }
}
