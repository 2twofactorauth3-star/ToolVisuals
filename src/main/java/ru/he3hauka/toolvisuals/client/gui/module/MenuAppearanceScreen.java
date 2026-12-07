package ru.he3hauka.toolvisuals.client.gui.module;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.config.MenuAppearance;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;

final class MenuAppearanceScreen extends Screen {
    private final VisualsScreen parent;
    private final List<Control> controls = new ArrayList<>();
    private int left, top, panelWidth, panelHeight;

    private record Control(VisualsButton button, Supplier<Component> label) {}

    MenuAppearanceScreen(VisualsScreen parent) {
        super(tr("title"));
        this.parent = parent;
    }

    @Override protected void init() {
        controls.clear();
        panelWidth = Math.min(370, width - 20);
        int pitch = Math.max(18, Math.min(35, (height - 65) / 7));
        panelHeight = 49 + 7 * pitch;
        left = (width - panelWidth) / 2;
        top = Math.max(0, (height - panelHeight) / 2);
        add(pitch, () -> tr("layout", choice(appearance().layout())), () -> {
            var a = appearance();
            set(new MenuAppearance(next(a.layout()), a.opening(), a.density(), a.accent(), a.translucent()));
        });
        add(pitch, () -> tr("opening", choice(appearance().opening())), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), next(a.opening()), a.density(), a.accent(), a.translucent()));
        });
        add(pitch, () -> tr("density", choice(appearance().density())), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), a.opening(), next(a.density()), a.accent(), a.translucent()));
        });
        add(pitch, () -> tr("accent", choice(appearance().accent())), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), a.opening(), a.density(), next(a.accent()), a.translucent()));
        });
        add(pitch, () -> tr("background", tr(appearance().translucent() ? "translucent" : "opaque")), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), a.opening(), a.density(), a.accent(), !a.translucent()));
        });
        add(pitch, () -> tr("reset"), () -> set(MenuAppearance.DEFAULT));
        add(pitch, () -> tr("apply"), this::onClose);
    }

    private void add(int pitch, Supplier<Component> label, Runnable action) {
        var button = addWidget(new VisualsButton(left + 12, top + 35 + pitch * controls.size(),
                panelWidth - 24, pitch - 3, label.get(), VisualsButton.Kind.CHIP, null, Component.empty(), action, null));
        controls.add(new Control(button, label));
    }

    private static MenuAppearance appearance() {
        return ToolVisualsClient.CONFIG.menuAppearance();
    }

    private void set(MenuAppearance appearance) {
        ToolVisualsClient.CONFIG.setMenuAppearance(appearance);
        controls.forEach(control -> control.button.setMessage(control.label.get()));
    }

    private static <E extends Enum<E>> E next(E current) {
        E[] choices = current.getDeclaringClass().getEnumConstants();
        return choices[(current.ordinal() + 1) % choices.length];
    }

    private static Component choice(Enum<?> value) {
        return tr(value.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static Component tr(String key, Object... args) {
        return UiI18n.tr("toolvisuals.menu_appearance." + key, args);
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        if (minecraft.level == null) extractPanorama(graphics, partial);
        graphics.fill(0, 0, width, height, 0x92060910);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        var look = appearance();
        var palette = new UiPalette(ToolVisualsClient.CONFIG.lightTheme() ? 1 : 0,
                look.layout() == MenuAppearance.Layout.NEW, look.accent().color);
        UiPaint.surface(graphics, left, top, panelWidth, panelHeight, 12, palette.panel, palette.border, 1);
        UiPaint.centered(graphics, getTitle().getString(), left, top + 3, panelWidth, 29, 1, palette.text, 1);
        controls.forEach(control -> control.button.frame(palette, 1, .05f));
        super.extractRenderState(graphics, mouseX, mouseY, partial);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public void onClose() {
        parent.previewAppearance();
        minecraft.gui.setScreen(parent);
    }

    @Override public boolean isPauseScreen() {
        return false;
    }
}
