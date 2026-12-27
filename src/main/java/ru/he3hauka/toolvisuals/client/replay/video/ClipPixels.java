package ru.he3hauka.toolvisuals.client.replay.video;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;

final class ClipPixels {
    private final BufferedImage output;
    private BufferedImage source;

    ClipPixels(ClipFormat format) {
        output = image(format.width(), format.height());
    }

    private static BufferedImage image(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    }

    private static int[] pixels(BufferedImage image) {
        return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }

    int[] convert(int[] rgba, int width, int height) {
        boolean exact = output.getWidth() == width && output.getHeight() == height;
        if (exact) source = output;
        else if (source == null || source.getWidth() != width || source.getHeight() != height) {
            source = image(width, height);
            Arrays.fill(pixels(output), 0);
        }
        int[] rgb = pixels(source);
        for (int y = 0; y < height; y++) {
            int offset = (height - 1 - y) * width;
            for (int x = 0; x < width; x++) {
                int value = rgba[y * width + x];
                rgb[offset + x] = ((value & 255) << 16) | (value & 65280) | ((value >>> 16) & 255);
            }
        }
        if (!exact) scale(width, height);
        return pixels(output);
    }

    private void scale(int width, int height) {
        double fit = Math.min((double) output.getWidth() / width, (double) output.getHeight() / height);
        int w = Math.max(1, (int) Math.round(width * fit));
        int h = Math.max(1, (int) Math.round(height * fit));
        var graphics = output.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, (output.getWidth() - w) / 2, (output.getHeight() - h) / 2, w, h, null);
        } finally {
            graphics.dispose();
        }
    }
}
