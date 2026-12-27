package ru.he3hauka.toolvisuals.client.hud.layout;

final class BlurTiles {
    static void index(float[] data, int count) {
        data[1] = 1;
        for (int first = 0; first < count; first += 4) {
            int bits = 0;
            for (int i = first; i < Math.min(count, first + 4); i++) {
                int offset = 4 + 8 * i;
                float x = data[offset], y = data[offset + 1];
                int left = tile(x - .00001f, 8);
                int right = tile(x + data[offset + 2] + .00001f, 8);
                int top = tile(y - .00001f, 4);
                int bottom = tile(y + data[offset + 3] + .00001f, 4);
                int row = ((1 << (right - left + 1)) - 1) << left;
                for (int j = top; j <= bottom; j++) bits |= row << (8 * j);
            }
            data[10 + first * 8] = bits & 65535;
            data[11 + first * 8] = bits >>> 16;
        }
    }

    private static int tile(float value, int size) {
        return Math.clamp((int)(value * size), 0, size - 1);
    }
}
