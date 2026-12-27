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
        panelWidth = Math.min(320, width - 16);
        int pitch = Math.max(16, Math.min(27, (height - 37) / 9));
        panelHeight = 33 + 9 * pitch;
        left = (width - panelWidth) / 2;
        top = Math.max(0, (height - panelHeight) / 2);
        add(pitch, () -> tr("layout", choice(appearance().layout())), () -> {
            var a = appearance();
            set(new MenuAppearance(next(a.layout()), a.opening(), a.density(), a.accent(), a.translucent(), a.activeStripe(), a.alignment(), a.glass()));
        });
        add(pitch, () -> tr("opening", choice(appearance().opening())), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), next(a.opening()), a.density(), a.accent(), a.translucent(), a.activeStripe(), a.alignment(), a.glass()));
        });
        add(pitch, () -> tr("density", choice(appearance().density())), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), a.opening(), next(a.density()), a.accent(), a.translucent(), a.activeStripe(), a.alignment(), a.glass()));
        });
        add(pitch, () -> tr("accent", choice(appearance().accent())), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), a.opening(), a.density(), next(a.accent()), a.translucent(), a.activeStripe(), a.alignment(), a.glass()));
        });
        add(pitch, () -> tr("background", tr(appearance().translucent() ? "translucent" : "opaque")), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), a.opening(), a.density(), a.accent(), !a.translucent(), a.activeStripe(), a.alignment(), a.glass()));
        });
        add(pitch, () -> tr("active_stripe", UiI18n.tr(appearance().activeStripe() ? "toolvisuals.ui.on" : "toolvisuals.ui.off")), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), a.opening(), a.density(), a.accent(), a.translucent(), !a.activeStripe(), a.alignment(), a.glass()));
        });
        add(pitch, () -> tr("alignment", choice(appearance().alignment())), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), a.opening(), a.density(), a.accent(), a.translucent(), a.activeStripe(), next(a.alignment()), a.glass()));
        });
        add(pitch, () -> tr("glass", UiI18n.tr(appearance().glass() ? "toolvisuals.ui.on" : "toolvisuals.ui.off")), () -> {
            var a = appearance();
            set(new MenuAppearance(a.layout(), a.opening(), a.density(), a.accent(), a.translucent(),
                    a.activeStripe(), a.alignment(), !a.glass()));
        });
        int actionY = top + 26 + pitch * controls.size() + 3;
        int actionWidth = (panelWidth - 24) / 2;
        add(left + 10, actionY, actionWidth, pitch - 3, () -> tr("reset"), () -> set(MenuAppearance.DEFAULT));
        add(left + panelWidth - 10 - actionWidth, actionY, actionWidth, pitch - 3, () -> tr("apply"), this::onClose);
    }

    private void add(int pitch, Supplier<Component> label, Runnable action) {
        add(left + 10, top + 26 + pitch * controls.size(), panelWidth - 20, pitch - 3, label, action);
    }

    private void add(int x, int y, int width, int height, Supplier<Component> label, Runnable action) {
        var button = addWidget(new VisualsButton(x, y, width, height, label.get(), VisualsButton.Kind.CHIP,
                null, Component.empty(), action, null));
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
        var palette = new UiPalette(ToolVisualsClient.CONFIG.lightTheme() ? 1 : 0, look.accent().color);
        UiPaint.surface(graphics, left, top, panelWidth, panelHeight, 12, palette.panel, palette.border, 1);
        UiPaint.centered(graphics, getTitle().getString(), left, top + 2, panelWidth, 22, .95f, palette.text, 1);
        for (var control : controls) {
            control.button.frame(palette, 1, .05f);
            control.button.extractRenderState(graphics, mouseX, mouseY, partial);
        }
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
