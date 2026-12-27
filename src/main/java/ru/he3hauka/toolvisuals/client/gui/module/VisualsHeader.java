package ru.he3hauka.toolvisuals.client.gui.module;

import com.mojang.blaze3d.Blaze3D;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.connection.policy.ClientFeature;
import ru.he3hauka.toolvisuals.client.gui.layout.UiViewport;
import ru.he3hauka.toolvisuals.client.gui.module.MenuLayoutScreen.Slot;
import ru.he3hauka.toolvisuals.client.gui.render.UiFont;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.render.UiTextRasterizer;
import ru.he3hauka.toolvisuals.client.gui.widget.CenteredEditBox;
import ru.he3hauka.toolvisuals.client.hud.layout.HudEditorScreen;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.client.localization.UiLanguage;
import ru.he3hauka.toolvisuals.client.module.ModuleCategory;
import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

final class VisualsHeader {
    private final VisualsScreen ui;

    VisualsHeader(VisualsScreen ui) {
        this.ui = ui;
    }

    void build() {
        ui.serverPolicyRevision = ui.config.serverPolicy.revision();
        ui.chrome.clear(); ui.modules.clear(); ui.paneControls.clear(); ui.rows.clear(); ui.popup.clear(); ui.moduleIds.clear(); ui.expandedChoice = null;
        ui.moduleSearch=null;ui.feedbackButton=null;
        var window = ui.client().getWindow();
        ui.viewport = new UiViewport(ui.width, ui.height, window.getGuiScale());
        var layout = new UiMenuLayout(ui.viewport.width, Math.max(240, ui.viewport.height - 46), ui.selectedModule != null);
        ui.px = layout.x; ui.py = layout.y; ui.pw = layout.width; ui.ph = layout.height;
        ui.moduleWidth = layout.moduleWidth; ui.paneWidth = layout.paneWidth; ui.compact = layout.compact;
        ui.sidebar = ui.newLayout() && ui.moduleWidth >= 430 && ui.ph >= 300;
        ui.columns = ui.config.menuAppearance().density() == MenuAppearance.Density.GRID
                && ui.moduleWidth - ui.modulesLeft() >= 404 ? 2 : 1;
        ui.fitModulePanel();
        ui.paneX = ui.compact ? ui.px + 18 : ui.px + ui.moduleWidth + 20;
        ui.paneTop = ui.py + 62; ui.paneBottom = ui.py + ui.ph - 18;
        boolean russian = ui.config.language() == UiLanguage.RUSSIAN;
        Component switchLanguage = ui.tr(russian ? "ui.language_to_en" : "ui.language_to_ru");
        add(ui.chrome, ui.pw - 104, 12, 28, 26, switchLanguage, ICON,
                russian ? UiPaint.Icon.FLAG_RU : UiPaint.Icon.FLAG_GB, switchLanguage, () -> {
                    ui.config.setLanguage(ui.config.language().next()); UiI18n.use(ui.config.language()); ui.reloadMenu();
                }, null);
        add(ui.chrome, ui.pw - 70, 12, 26, 26, ui.tr("ui.theme"), ICON, UiPaint.Icon.SUN, ui.tr("ui.theme"),
                () -> ui.config.setLightTheme(!ui.config.lightTheme()), null);
        add(ui.chrome, ui.pw - 137, 12, 26, 26, ui.tr("menu_appearance.title"), ICON, UiPaint.Icon.SETTINGS,
                ui.tr("menu_appearance.title"), () -> ui.client().gui.setScreen(new MenuAppearanceScreen(ui)), null);
        add(ui.chrome, ui.pw - 38, 12, 26, 26, ui.tr("ui.close"), ICON, UiPaint.Icon.CLOSE, ui.tr("ui.close"), ui::closeMenu, null);
        ui.hudEditorButton = ui.config.available(ClientFeature.HUD_EDITOR)
                ? add(ui.chrome, (ui.pw - 208) / 2, ui.ph + 10, 208, 34, ui.tr("hud.edit"), CHIP, UiPaint.Icon.HUD,
                ui.tr("hud.edit_hint"), () -> ui.client().gui.setScreen(new HudEditorScreen(ui)), null) : null;
        if (!(ui.compact && ui.selectedModule != null)) {
            var categories = Arrays.stream(ModuleCategory.values()).filter(next -> next != ModuleCategory.FRIENDS
                    || ui.config.available(ClientFeature.FRIENDS)).toArray(ModuleCategory[]::new);
            if (ui.sidebar) {
                int pitch = Math.min(33, (ui.ph - 76) / categories.length);
                ui.sidebarHeight = pitch * categories.length + 8;
                for (int i = 0; i < categories.length; i++) {
                    ModuleCategory next = categories[i];
                    var tab = add(ui.chrome, 16, 58 + i * pitch, ui.modulesLeft() - 30, pitch - 3, next.label(), TAB, categoryIcon(next),
                            next.description(), () -> ui.navigation.selectCategory(next), () -> ui.moduleQuery.isBlank() && ui.category == next);
                    tab.sidebarAlignment = ui.config.menuAppearance().alignment();
                }
            } else {
                int available = ui.moduleWidth - 32;
                int[] widths = Arrays.stream(categories).mapToInt(tab -> (int)Math.ceil(UiTextRasterizer.metrics(13).width(tab.label().getString())) + 32).toArray();
                boolean stacked = Arrays.stream(widths).sum() > available;
                if (stacked) widths = Arrays.stream(categories).mapToInt(tab -> (int)Math.ceil(UiTextRasterizer.metrics(12).width(tab.label().getString())) + 14).toArray();
                int minimum = Arrays.stream(widths).sum(), remaining = available - minimum, tabX = 16;
                for (int i = 0; i < categories.length; i++) {
                    ModuleCategory next = categories[i];
                    int tabWidth = widths[i] + (i + 1) * remaining / categories.length - i * remaining / categories.length;
                    var tab = add(ui.chrome, tabX, 58, tabWidth - 2, 30, next.label(), TAB,
                            categoryIcon(next), next.description(), () -> ui.navigation.selectCategory(next), () -> ui.moduleQuery.isBlank()&&ui.category == next);
                    tab.stackedTab = stacked;
                    tabX += tabWidth;
                }
            }
            int searchControlTop = ui.sidebar ? 56 : ui.ph - 35;
            add(ui.chrome, ui.moduleWidth - 43, searchControlTop, 26, 24, ui.tr("keybinds"), ICON, UiPaint.Icon.KEYBOARD,
                    ui.tr("keybinds"), () -> ui.client().gui.setScreen(new KeyBindsScreen(ui,ui.client().options)), null);
            ui.moduleSearch=ui.register(new CenteredEditBox(UiFont.get(),0,0,ui.moduleWidth-ui.modulesLeft()-109,28,ui.tr("module_search.hint")));
            ui.moduleSearch.setBordered(false);ui.moduleSearch.setTextShadow(false);ui.moduleSearch.setMaxLength(80);ui.moduleSearch.setValue(ui.moduleQuery);
            ui.moduleSearch.setResponder(text->{ui.moduleQuery=text;ui.moduleScrollTarget=0;ui.moduleScroll.snap(0);ui.modules.forEach(slot->ui.discard(slot.button));ui.modules.clear();ui.moduleIds.clear();ui.navigation.buildModules();ui.positionWidgets();});
            add(ui.chrome,ui.moduleWidth-75,searchControlTop,24,24,ui.tr("ui.clear_search"),ICON,UiPaint.Icon.CLOSE,ui.tr("ui.clear_search"),()->ui.moduleSearch.setValue(""),null);
            ui.feedbackButton=ui.register(new VisualsButton(0,0,200,32,Component.literal("t.me/toolvisuals"),CHIP,UiPaint.Icon.ARROW,
                    ui.tr("module_search.contact"),()->Blaze3D.openUri(ui.FEEDBACK_URL),null));
            ui.navigation.buildModules();
        }
        if (ui.selectedModule != null) ui.navigation.buildPane(); else ui.search = null;
        ui.positionWidgets(); ui.setFocused(null); ui.lastFrame = System.nanoTime();
    }
    VisualsButton add(List<Slot> group, int x, int y, int width, int height, Component label,
                              VisualsButton.Kind kind, UiPaint.Icon icon, Component hint, Runnable action, BooleanSupplier selected) {
        var button = ui.register(new VisualsButton(x, y, width, height, label, kind, icon, hint, action, selected));
        group.add(new Slot(button, x, y)); return button;
    }
    static UiPaint.Icon categoryIcon(ModuleCategory category) {
        return switch (category) {
            case WORLD -> UiPaint.Icon.WORLD;
            case PLAYER -> UiPaint.Icon.PLAYER;
            case RENDER -> UiPaint.Icon.RENDER;
            case HUD -> UiPaint.Icon.HUD;
            case CONFIGS -> UiPaint.Icon.SETTINGS;
            case FRIENDS -> UiPaint.Icon.PLAYER;
            case FAVORITES -> UiPaint.Icon.STAR;
        };
    }
}
