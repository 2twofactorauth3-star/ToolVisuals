package toolrise.linux;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JPanel;

final class Artwork {
    static final Color INK = new Color(0x231e40);
    static final Color PURPLE = new Color(0x6a48dd);
    static final Color MIST = new Color(0xefecff);
    static final Color MUTED = new Color(0x61597d);
    final BufferedImage icon;
    private final BufferedImage scene;
    private final Font normal;
    private final Font bold;

    Artwork() throws Exception {
        try (var a = Client.resource("regular.ttf"); var b = Client.resource("bold.ttf");
             var i = Client.resource("logo.jpg"); var s = Client.resource("scene.jpg")) {
            normal = Font.createFont(Font.TRUETYPE_FONT, a);
            bold = Font.createFont(Font.TRUETYPE_FONT, b);
            icon = ImageIO.read(i);
            scene = ImageIO.read(s);
        }
    }

    Font font(float size, boolean heavy) {
        return (heavy ? bold : normal).deriveFont(size);
    }

    void draw(Graphics context, Client client) {
        var g = (Graphics2D)context.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(Color.WHITE);
        g.fillRoundRect(22, 267, 816, 223, 32, 32);
        var before = g.getClip();
        g.clip(new RoundRectangle2D.Float(25, 16, 36, 36, 18, 18));
        g.drawImage(icon, 25, 16, 36, 36, null);
        g.setClip(before);
        g.setFont(font(18, true));
        g.setColor(INK);
        g.drawString("ToolLauncher", 73, 42);
        g.setFont(font(11, false));
        g.setColor(MUTED);
        g.drawString("LINUX", 243, 41);
        g.clip(new RoundRectangle2D.Float(22, 66, 816, 186, 36, 36));
        int h = Math.max(186, scene.getHeight() * 816 / scene.getWidth());
        g.drawImage(scene, 22, 159 - h / 2, 816, h, null);
        g.setPaint(new GradientPaint(22, 150, new Color(0xEC1B133D, true), 775, 150, new Color(0x121B133D, true)));
        g.fillRect(22, 66, 816, 186);
        g.setColor(Color.WHITE);
        g.setFont(font(12, true));
        g.drawString("MINECRAFT   /   " + client.game(), 52, 112);
        g.setFont(font(36, true));
        g.drawString("ToolVisuals", 49, 166);
        g.setFont(font(13, false));
        g.drawString("v" + client.version() + "     •     Fabric " + client.loader() + "     •     Java " + client.java(), 52, 211);
        g.dispose();
    }

    JButton button(JPanel panel, int x, int y, int w, int h, boolean primary, Runnable click) {
        JButton button = new JButton() {
            @Override protected void paintComponent(Graphics context) {
                var g = (Graphics2D)context.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                var color = primary ? PURPLE : MIST;
                if (getModel().isRollover()) color = primary ? new Color(0x5432cc) : new Color(0xddd7ff);
                g.setColor(color);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 22, 22);
                if (hasFocus()) {
                    g.setColor(primary ? Color.WHITE : PURPLE);
                    g.drawRoundRect(3, 3, getWidth() - 7, getHeight() - 7, 17, 17);
                }
                g.dispose();
                super.paintComponent(context);
            }
        };
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setBorder(null);
        button.setFont(font(primary ? 14 : 12, true));
        button.setForeground(primary ? Color.WHITE : PURPLE);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBounds(x, y, w, h);
        button.addActionListener(event -> click.run());
        panel.add(button);
        return button;
    }
}
