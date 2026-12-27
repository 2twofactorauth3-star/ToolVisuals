package ru.he3hauka.toolvisuals.client.hud.near;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.friends.Friends;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.render.UiSprites;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

final class NearRadar {
    static boolean friend(NearbyPlayers.Entry entry) {
        var config = ToolVisualsClient.CONFIG;
        return config.flag(NEAR_PLUS) && config.flag(NEAR_FRIENDS) && Friends.available()
                && ToolVisualsClient.FRIENDS.get(entry.name()) != null;
    }

    static int color(NearbyPlayers.Entry entry, UiPalette palette) {
        if (!friend(entry)) return palette.accentText;
        return UiPalette.mix(0xff79e5a0, 0xff156b49, (palette.text & 255) < 128 ? 1 : 0);
    }

    static boolean height() {
        var config = ToolVisualsClient.CONFIG;
        return config.flag(NEAR_PLUS) && config.flag(NEAR_HEIGHT);
    }

    static void chevron(GuiGraphicsExtractor g, float x, float y, double dy, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate((float)Math.copySign(Math.PI / 2, -dy));
        UiPaint.icon(g, UiPaint.Icon.CHEVRON, -6, -6, 12, color, 1);
        g.pose().popMatrix();
    }

    static double range(double distance, double radius) {
        return 42 * Math.sqrt(Math.min(1, distance / radius));
    }

    static void draw(GuiGraphicsExtractor g, UiPalette p, NearbyPlayers nearby, float x, float y, int radius, float yaw) {
        UiPaint.rounded(g, x - 49, y - 49, 98, 98, 49, UiPaint.alpha(p.inset, .8f));
        UiSprites.ring(g, x, y, 49, 1, p.border);
        UiSprites.ring(g, x, y, 25, 1, p.border);
        UiPaint.rounded(g, x - 47, y - .5f, 94, 1, .5f, p.border);
        UiPaint.rounded(g, x - .5f, y - 47, 1, 94, .5f, p.border);
        boolean elevation = height();
        float partial = net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (int i = nearby.rows.size() - 1; i >= 0; i--) {
            var entry = nearby.rows.get(i);
            double rx = entry.x(partial), rz = entry.z(partial);
            double distance = range(Math.hypot(rx, rz), radius);
            double angle = Math.atan2(-rx, rz) - Math.toRadians(yaw) - Math.PI / 2;
            float dx = x + (float)(Math.cos(angle) * distance);
            float dy = y + (float)(Math.sin(angle) * distance);
            int color = color(entry, p);
            UiPaint.rounded(g, dx - 3, dy - 3, 6, 6, 3, color);
            if (elevation && Math.abs(entry.dy()) >= 2)
                chevron(g, dx, dy + (entry.dy() > 0 ? -6 : 6), entry.dy(), color);
        }
        chevron(g, x, y, 1, p.text);
    }
}
