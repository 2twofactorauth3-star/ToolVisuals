package ru.he3hauka.toolvisuals.client.graffiti;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import ru.he3hauka.toolvisuals.client.gui.module.ArtPanel;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.network.graffiti.GraffitiWire.Drawing;
import ru.he3hauka.toolvisuals.storage.AtomicFiles;

public final class GraffitiScreen extends ArtPanel {
    private static final String PREFIX = "toolvisuals.graffiti.";
    private static final String[] ACTIONS = {"undo", "clear", "mine", "save", "remove", "place"};
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("toolvisuals/graffiti/mine.bin");
    private final SprayArt art;
    private Drawing saved;
    private int brush = 9, lastX, lastY, stroke = -1;
    private String status = "hint";

    public GraffitiScreen(Screen parent) {
        super(parent, UiI18n.tr(PREFIX + "title"), 448, 320);
        try {
            if (Files.isRegularFile(file) && Files.size(file) == 128) saved = new Drawing(Files.readAllBytes(file));
        } catch (IOException | SecurityException | IllegalArgumentException ignored) {
            status = "missing";
        }
        art = new SprayArt(saved);
    }

    private static String text(String key) { return UiI18n.tr(PREFIX + key).getString(); }

    @Override protected void drawPanel(GuiGraphicsExtractor g, int mx, int my) {
        label(g, text("title"), 16, 8, 224, 1.15f, palette.text);
        label(g, text(GraffitiClient.shared() ? "online" : "local"), 256, 8, 176, .9f, palette.accentText);
        var drawing = art.drawing();
        for (int i = 0; i < 256; i++) {
            int col = i % 16, row = i / 16;
            int x = 16 + col * 14, y = 44 + row * 14;
            int ink = drawing.pixel(col, row);
            int bg = (col + row) % 2 == 0 ? 0xff484962 : 0xff3d3e53;
            g.fill(x, y, x + 14, y + 14, ink == 0 ? bg : SprayArt.COLORS[ink]);
            if (mx >= x && mx < x + 14 && my >= y && my < y + 14) g.fill(x, y, x + 14, y + 14, 0x66ffffff);
        }
        for (int i = 0; i < 4; i++) button(g, SprayArt.PRESETS.get(i), 256 + i * 45, 44, 41, false);
        for (int i = 0; i < 16; i++) {
            int x = 256 + i % 8 * 22, y = 84 + i / 8 * 24;
            UiPaint.rounded(g, x - 1, y - 1, 21, 21, 5, brush == i ? palette.accent : palette.border);
            if (i == 0) label(g, "×", x, y - 4, 19, .9f, palette.text);
            else UiPaint.rounded(g, x + 2, y + 2, 15, 15, 3, SprayArt.COLORS[i]);
        }
        for (int i = 0; i < ACTIONS.length; i++) {
            button(g, text(ACTIONS[i]), 256 + i % 2 * 90, 146 + i / 2 * 48, 86, i == 5);
        }
        label(g, text(status), 12, 280, 318, .83f, palette.muted);
        button(g, text("back"), 346, 280, 86, false);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        int x = localX(event.x()), y = localY(event.y());
        if (event.button() == 0 || event.button() == 1) {
            status = "hint";
            if (inside(x, y)) {
                stroke = event.button() == 1 ? 0 : brush;
                art.begin();
                lastX = (x - 16) / 14;
                lastY = (y - 44) / 14;
                art.line(lastX, lastY, lastX, lastY, stroke);
                return true;
            }
        }
        if (event.button() != 0 || x < 256 || x >= 432) return false;
        int offset = x - 256;
        if (y >= 44 && y < 70 && offset % 45 < 41) art.select(offset / 45);
        else if (y >= 84 && y < 130) brush = offset / 22 + (y - 84) / 24 * 8;
        else if (y >= 146 && y < 268 && (y - 146) % 48 < 26 && offset % 90 < 86) {
            action(ACTIONS[(y - 146) / 48 * 2 + offset / 90]);
        } else if (x >= 346 && y >= 280 && y < 306) onClose();
        return true;
    }

    private static boolean inside(int x, int y) {
        return x >= 16 && x < 240 && y >= 44 && y < 268;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (stroke < 0) return false;
        int x = localX(event.x()), y = localY(event.y());
        if (!inside(x, y)) {
            stroke = -1;
            return true;
        }
        int col = (x - 16) / 14, row = (y - 44) / 14;
        art.line(lastX, lastY, col, row, stroke);
        lastX = col;
        lastY = row;
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        stroke = -1;
        return true;
    }

    private void action(String key) {
        switch (key) {
            case "undo" -> art.undo();
            case "clear" -> art.replace(null);
            case "mine" -> {
                if (saved == null) status = "missing";
                else art.replace(saved);
            }
            case "save" -> {
                var current = art.drawing();
                try {
                    AtomicFiles.write(file, current.copy());
                    saved = current;
                    status = "saved";
                } catch (IOException | SecurityException e) {
                    status = "error";
                }
            }
            case "remove", "place" -> {
                String error = GraffitiClient.apply(key.equals("remove") ? null : art.drawing());
                if (error == null) minecraft.gui.setScreen(null);
                else status = error;
            }
        }
    }
}
