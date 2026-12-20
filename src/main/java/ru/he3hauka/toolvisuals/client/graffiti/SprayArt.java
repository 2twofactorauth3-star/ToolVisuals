package ru.he3hauka.toolvisuals.client.graffiti;

import java.util.ArrayDeque;
import java.util.List;
import static ru.he3hauka.toolvisuals.network.graffiti.GraffitiWire.*;

final class SprayArt {
    static final int[] COLORS = {
            0, 0xfffafaff, 0xff181628, 0xff706b8e, 0xffff4267, 0xffff872f, 0xffffdf54, 0xff97f547,
            0xff23dd89, 0xff40f3ef, 0xff37adff, 0xff505aff, 0xff9543ef, 0xffe252ff, 0xffff91bb, 0xffab604b
    };
    static final List<String> PRESETS = List.of("WW", "GG", "GL", "HF");
    private final ArrayDeque<byte[]> history = new ArrayDeque<>();
    private byte[] pixels;

    SprayArt(Drawing saved) {
        pixels = saved == null ? stamp(0) : saved.copy();
    }

    Drawing drawing() { return new Drawing(pixels); }

    void begin() {
        if (history.size() >= 32) history.removeFirst();
        history.addLast(pixels.clone());
    }

    void undo() {
        if (!history.isEmpty()) pixels = history.removeLast();
    }

    void select(int preset) {
        begin();
        pixels = stamp(preset);
    }

    void replace(Drawing drawing) {
        begin();
        pixels = drawing == null ? new byte[BYTES] : drawing.copy();
    }

    void line(int x, int y, int endX, int endY, int ink) {
        int n = Math.max(1, Math.max(Math.abs(endX - x), Math.abs(endY - y)));
        for (int i = 0; i <= n; i++) {
            float t = (float)i / n;
            put(pixels, Math.round(x + t * (endX - x)), Math.round(y + t * (endY - y)), ink);
        }
    }

    private static void put(byte[] image, int x, int y, int ink) {
        int index = y * 8 + x / 2, shift = (x & 1) * 4;
        image[index] = (byte)((image[index] & ~(15 << shift)) | ink << shift);
    }

    private static int[] letter(char ch) {
        return switch (ch) {
            case 'W' -> new int[]{17,17,17,21,21,31,10};
            case 'G' -> new int[]{14,17,16,23,17,17,15};
            case 'L' -> new int[]{16,16,16,16,16,16,31};
            case 'H' -> new int[]{17,17,17,31,17,17,17};
            case 'F' -> new int[]{31,16,16,30,16,16,16};
            default -> throw new IllegalArgumentException();
        };
    }

    private static byte[] stamp(int preset) {
        byte[] image = new byte[BYTES];
        int accent = 9 - preset;
        for (int pass = 0; pass <= 1; pass++) {
            for (int i = 0; i < 2; i++) {
                int[] glyph = letter(PRESETS.get(preset).charAt(i));
                for (int y = 0; y < 7; y++) {
                    for (int x = 0; x < 5; x++) {
                        if ((glyph[y] & (16 >> x)) == 0) continue;
                        int u = 2 + i * 7 + x, v = 4 + y;
                        if (pass == 0) {
                            for (int dy = -1; dy <= 2; dy++) {
                                for (int dx = -1; dx <= 1; dx++) put(image, u + dx, v + dy, 2);
                            }
                        } else put(image, u, v, y < 3 ? 1 : accent);
                    }
                }
            }
        }
        for (int i = 0; i < 3; i++) {
            put(image, 12 + i, 1, accent);
            put(image, 13, i, 1);
            put(image, 2 + i, 14, accent);
            put(image, 3, 13 + i, 1);
        }
        return image;
    }
}
