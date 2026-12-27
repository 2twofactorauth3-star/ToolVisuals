package ru.he3hauka.toolvisuals.client.hud.near;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.hud.HudFormats;
import ru.he3hauka.toolvisuals.client.hud.layout.HudElement;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPanels;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPlacement;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.client.nameprotect.NameProtect;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class BetterNearHud {
    private static final int WIDTH = 250;
    private static final int HEADER = 28;
    private static final int ROW = 22;

    public static void draw(GuiGraphicsExtractor g, UiPalette palette) {
        var client = Minecraft.getInstance();
        if (client.player == null) return;
        int radius = (int)ToolVisualsClient.CONFIG.value(NEAR_RADIUS);
        var config = ToolVisualsClient.CONFIG;
        boolean plus = config.flag(NEAR_PLUS);
        boolean radar = plus && config.flag(NEAR_RADAR);
        int limit = plus ? (int)config.value(NEAR_ROWS) : 8;
        var players = HudPlacement.samples() ? NearbyPlayers.sample(radius)
                : SmartRadar.nearby(client, radius, radar ? 64 : limit);
        if (HudPlacement.preview() && players.rows.isEmpty()) players = NearbyPlayers.sample(radius);
        int shown = Math.min(players.rows.size(), limit);
        int extra = players.count() - shown;
        int lines = Math.max(1, shown + (extra > 0 ? 1 : 0));
        int height = HEADER + 4 + Math.max(radar ? 110 : 0, ROW * lines);
        int width = WIDTH + (radar ? 110 : 0);
        var window = client.getWindow();
        float scale = Math.clamp(window.getHeight() / 720f, 1, 2)
                * ToolVisualsClient.CONFIG.number(NEAR_SCALE) / window.getGuiScale();
        float x = HudFormats.position(g.guiWidth() / scale, width, HudPlacement.value(NEAR_X));
        float y = HudFormats.position(g.guiHeight() / scale, height, HudPlacement.value(NEAR_Y));
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        HudPlacement.place(g, HudElement.NEAR, x, y, width, height);
        try {
            HudPanels.panel(g, x, y, width, height, 8, palette.hudPanel);
            UiPaint.icon(g, UiPaint.Icon.PLAYER, x + 8, y + 6, 16, palette.accentText, 1);
            String title = UiI18n.tr("toolvisuals.near.title", players.count()).getString();
            UiPaint.baseline(g, title, x + 29, UiPaint.textBaseline(g, y, HEADER, .86f), .86f, palette.text, 1);
            String range = UiI18n.tr("toolvisuals.near.radius", radius).getString();
            right(g, range, x + width - 10, y + 3, palette.muted);
            UiPaint.rounded(g, x + 9, y + HEADER - 1, width - 18, 1, .5f, palette.border);
            float top = y + HEADER;
            if (radar) NearRadar.draw(g, palette, players, x + WIDTH + 50, top + 55, radius, client.player.getYRot());
            for (var entry : players.rows.subList(0, shown)) {
                row(g, palette, entry, client.player.getYRot(), x, top);
                top += ROW;
            }
            if (extra > 0 || players.count() == 0) {
                String text = extra > 0 ? UiI18n.tr("toolvisuals.client_list.more", extra).getString()
                        : UiI18n.tr("toolvisuals.near.empty").getString();
                UiPaint.baseline(g, text, x + 11, UiPaint.textBaseline(g, top, ROW, .75f), .75f, palette.muted, 1);
            }
        } finally {
            g.pose().popMatrix();
            g.pose().popMatrix();
        }
    }

    private static void row(GuiGraphicsExtractor g, UiPalette palette, NearbyPlayers.Entry entry, float yaw,
                            float x, float y) {
        int accent = NearRadar.color(entry, palette);
        if (entry.vertical()) {
            UiPaint.rounded(g, x + 13, y + 8, 6, 6, 3, accent);
        } else {
            g.pose().pushMatrix();
            g.pose().translate(x + 16, y + ROW / 2f);
            g.pose().rotate(entry.rotation(yaw));
            UiPaint.icon(g, UiPaint.Icon.ARROW, -10, -10, 20, accent, 1);
            g.pose().popMatrix();
        }
        var name = Component.literal(NameProtect.text(entry.name()));
        UiPaint.baseline(g, UiPaint.fit(g, name, WIDTH - 131, .8f), x + 30,
                UiPaint.textBaseline(g, y, ROW, .8f), .8f, NearRadar.friend(entry) ? accent : palette.text, 1);
        String elevation = entry.elevation();
        if (!elevation.isEmpty()) {
            right(g, elevation, x + WIDTH - 64, y, palette.muted);
            if (NearRadar.height()) NearRadar.chevron(g, x + WIDTH - 56, y + 11, entry.dy(), accent);
        }
        String distance = UiI18n.tr("toolvisuals.near.distance", Math.round(entry.distance())).getString();
        right(g, distance, x + WIDTH - 10, y, accent);
    }

    private static void right(GuiGraphicsExtractor g, String text, float end, float y, int color) {
        UiPaint.baseline(g, text, end - UiPaint.textWidth(g, text, .75f),
                UiPaint.textBaseline(g, y, ROW, .75f), .75f, color, 1);
    }
}
