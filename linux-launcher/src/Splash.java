package toolrise.linux;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;

final class Splash {
    public static void main(String[] args) throws Exception {
        var art = new Artwork();
        Path file = Path.of(args[0]);
        var image = new BufferedImage(480, 224, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.clip(new RoundRectangle2D.Float(0, 0, 480, 224, 36, 36));
        try (var input = Client.resource("scene.jpg")) {
            var scene = ImageIO.read(input);
            int h = Math.max(224, scene.getHeight() * 480 / scene.getWidth());
            g.drawImage(scene, 0, 112 - h / 2, 480, h, null);
        }
        g.setPaint(new GradientPaint(0, 0, new Color(0xf81b133d, true), 460, 110, new Color(0x581b133d, true)));
        g.fillRect(0, 0, 480, 224);
        g.setColor(Color.WHITE);
        g.setFont(art.font(12, true));
        g.drawString("TOOLVISUALS   /   LINUX", 34, 54);
        g.setFont(art.font(32, true));
        g.drawString("ToolLauncher", 32, 113);
        for (int i = 0; i < 3; i++) {
            g.setColor(new Color(255, 255, 255, 255 - i * 75));
            g.fillOval(35 + 17 * i, 166, 9, 9);
        }
        g.dispose();
        if (!ImageIO.write(image, "png", file.toFile())) throw new IOException("Missing PNG writer");
    }
}
