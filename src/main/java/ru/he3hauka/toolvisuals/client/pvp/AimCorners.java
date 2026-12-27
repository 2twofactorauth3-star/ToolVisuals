package ru.he3hauka.toolvisuals.client.pvp;

import java.awt.image.BufferedImage;
import java.util.function.Supplier;

final class AimCorners {
    static final Supplier<BufferedImage> READY = () -> raster(true);
    static final Supplier<BufferedImage> CHARGING = () -> raster(false);
    static final long PERIOD = 7_200_000_000L;

    static float rotation(long nanos) {
        return (float) (Math.floorMod(nanos, PERIOD) * (Math.TAU / PERIOD));
    }

    static float size(float projected, float height, float scale, float setting) {
        float maximum = height * .44f;
        float minimum = Math.min(maximum, 62 * scale);
        return Math.clamp(projected * (.61f + .079f * setting), minimum, maximum);
    }

    private static BufferedImage raster(boolean ready) {
        var image = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) {
                int rgba = corner(127.5 - x, 127.5 - y, ready);
                image.setRGB(x, y, rgba);
                image.setRGB(255 - x, y, rgba);
                image.setRGB(x, 255 - y, rgba);
                image.setRGB(255 - x, 255 - y, rgba);
            }
        }
        return image;
    }

    private static int corner(double x, double y, boolean ready) {
        double outer = Math.max(x, y);
        double inner = Math.min(x, y);
        double distance = inner > 68
                ? Math.abs(Math.hypot(outer - 68, inner - 68) - 18)
                : Math.hypot(outer - 86, Math.max(0, 29 - inner));
        if (distance > 38 || inner < 9) return 0;
        double taper = Math.clamp((inner - 27) / 42, 0, 1);
        double edge = distance - 4.1 - taper * 2.4;
        double glow = Math.max(0, edge);
        double halo = .6 * Math.exp(-glow * glow / 74) + .36 * Math.exp(-glow * glow / 340);
        double core = Math.clamp(.7 - edge * .48, 0, 1);
        double light = Math.exp(-distance * distance / 9) * (.54 + .46 * taper);
        int color = blend(ready ? 0x791aff : 0xfc6409, ready ? 0xc246ff : 0xffc235, core);
        color = blend(color, ready ? 0xf6d8ff : 0xfffacc, light);
        int alpha = (int) Math.round(252 * Math.max(halo, core));
        return alpha << 24 | color;
    }

    private static int blend(int base, int top, double t) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            double channel = (base >> shift & 255) * (1 - t) + (top >> shift & 255) * t;
            result |= (int) Math.round(channel) << shift;
        }
        return result;
    }
}
