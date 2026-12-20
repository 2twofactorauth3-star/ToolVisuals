package ru.he3hauka.toolvisuals.client.gui.module;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;

public abstract class ArtPanel extends Screen {
    private final Screen parent;
    private final int w, h;
    private float scale, left, top;
    protected UiPalette palette;
    private int mouseX, mouseY;

    protected ArtPanel(Screen parent, Component title, int w, int h) {
        super(title);
        this.parent = parent;
        this.w = w;
        this.h = h;
    }

    @Override protected void init() {
        var config = ToolVisualsClient.CONFIG;
        palette = new UiPalette(config.lightTheme() ? 1 : 0, config.menuAppearance().accent().color);
        scale = Math.min(1f, Math.min(width / (w + 16f), height / (h + 16f)));
        left = (width / scale - w) / 2;
        top = (height / scale - h) / 2;
    }

    protected int localX(double x) { return (int)Math.floor(x / scale - left); }
    protected int localY(double y) { return (int)Math.floor(y / scale - top); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0x98070813);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        mouseX = localX(mx);
        mouseY = localY(my);
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        g.pose().translate(left, top);
        UiPaint.rounded(g, -1, -1, w + 2, h + 2, 13, palette.border);
        UiPaint.rounded(g, 0, 0, w, h, 12, palette.panel);
        drawPanel(g, mouseX, mouseY);
        g.pose().popMatrix();
    }

    protected abstract void drawPanel(GuiGraphicsExtractor g, int mx, int my);

    protected void label(GuiGraphicsExtractor g, String text, int x, int y, int width, float size, int color) {
        UiPaint.centered(g, UiPaint.fit(g, Component.literal(text), width - 6, size), x, y, width, 26, size, color, 1);
    }

    protected void button(GuiGraphicsExtractor g, String text, int x, int y, int width, boolean main) {
        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 26;
        int fill = main ? palette.accent : hover ? palette.hover : palette.raised;
        UiPaint.rounded(g, x, y, width, 26, 6, fill);
        label(g, text, x, y, width, .86f, main ? 0xffffffff : palette.text);
    }
}
