package ru.he3hauka.toolvisuals.client.talisman;

import com.mojang.blaze3d.platform.NativeImage;

final class LegacyGlint {
    private LegacyGlint() {}

    static NativeImage prepare(NativeImage image, double multiplier) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getPixel(x, y);
                image.setPixel(x, y, pixel & 0xff000000 | scale(pixel >> 16, multiplier) << 16
                        | scale(pixel >> 8, multiplier) << 8 | scale(pixel, multiplier));
            }
        }
        return image;
    }

    private static int scale(int channel, double multiplier) {
        return Math.round(RuneTextures.scaled(channel, multiplier, 3));
    }
}
