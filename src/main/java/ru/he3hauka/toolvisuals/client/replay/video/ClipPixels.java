package ru.he3hauka.toolvisuals.client.replay.video;

import com.sun.jna.Pointer;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import ru.he3hauka.toolvisuals.client.optimization.frame.FrameCore;

final class ClipPixels {
    private final ClipFormat format;
    private BufferedImage output;
    private BufferedImage source;

    ClipPixels(ClipFormat format) {
        this.format = format;
    }

    void convert(ByteBuffer rgba, int width, int height, Pointer destination, int bytes) {
        if (width <= 0 || height <= 0 || (long) width * height > 16777216
                || rgba.remaining() != width * height * 4 || destination == null
                || bytes != format.width() * format.height() * 4) throw new IllegalArgumentException("Invalid frame");
        if (FrameCore.pixels(rgba, width, height, destination, format.width(), format.height(), bytes)) return;
        portable(rgba, width, height, destination);
    }

    private void portable(ByteBuffer rgba, int width, int height, Pointer destination) {
        if (output == null) output = new BufferedImage(format.width(), format.height(), BufferedImage.TYPE_INT_RGB);
        if (source == null || source.getWidth() != width || source.getHeight() != height)
            source = new BufferedImage(width, height, BufferedImage.TYPE_INT_BGR);
        var input = ((DataBufferInt) source.getRaster().getDataBuffer()).getData();
        rgba.duplicate().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(input);
        double fit = Math.min((double) format.width() / width, (double) format.height() / height);
        int w = Math.max(1, (int) Math.round(width * fit));
        int h = Math.max(1, (int) Math.round(height * fit));
        int x = (format.width() - w) / 2;
        int y = (format.height() - h) / 2;
        var graphics = output.createGraphics();
        try {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, format.width(), format.height());
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, x, y + h, x + w, y, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        var rgb = ((DataBufferInt) output.getRaster().getDataBuffer()).getData();
        destination.write(0, rgb, 0, rgb.length);
    }
}
