package ru.he3hauka.toolvisuals.client.gui.module;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.gui.animation.Motion;
import ru.he3hauka.toolvisuals.client.gui.input.MovementScreen;
import ru.he3hauka.toolvisuals.client.gui.layout.UiViewport;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.client.module.ModuleCategory;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.render.filter.RenderCategory;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;
import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

abstract class MenuLayoutScreen extends Screen implements MovementScreen {
    long serverPolicyRevision = Long.MIN_VALUE;
    public boolean settingsAvailable() { return selectedModule == null || config.available(selectedModule); }
    void refreshServerPolicy() {
        long revision = config.serverPolicy.revision();
        if (serverPolicyRevision == revision) return;
        serverPolicyRevision = revision;
        if (!settingsAvailable()) selectedModule = null;
        rebuildWidgets();
    }
    static final int OPTION_PITCH = 36, SETTING_PITCH = 58, MODULE_ACTION_WIDTH = 32;
    static final URI FEEDBACK_URL=URI.create("https://t.me/toolvisuals");
    static ModuleCategory lastCategory = ModuleCategory.WORLD;
    final ClientConfig config = ToolVisualsClient.CONFIG;
    final List<Slot> chrome = new ArrayList<>(), modules = new ArrayList<>(), paneControls = new ArrayList<>();
    final List<AbstractWidget> rows = new ArrayList<>();
    final List<VisualsButton> popup = new ArrayList<>();
    final Map<VisualsButton, VisualModule> moduleIds = new LinkedHashMap<>();
    final Motion opening = new Motion(0), paneOpening = new Motion(0), moduleScroll = new Motion(0), scroll = new Motion(0);
    final Motion theme = new Motion(config.lightTheme() ? 1 : 0);
    UiViewport viewport;
    UiPalette palette = new UiPalette(0);
    ModuleCategory category = lastCategory;
    VisualModule selectedModule;
    RenderCategory filter;
    List<RenderOption> filtered = List.of();
    EditBox search;
    EditBox moduleSearch;
    String moduleQuery="";
    EditBox textSettingField;
    VisualsButton hudEditorButton;
    VisualsButton feedbackButton;
    String query = "";
    VisualSetting expandedChoice;
    boolean closing, compact, sidebar, draggingScroll, draggingModules;
    int px, py, pw, ph, moduleWidth, columns, sidebarHeight, paneX, paneWidth, paneTop, paneBottom;
    int listX, listY, listWidth, listBottom, contentHeight;
    int popupX, popupY, popupWidth, popupHeight, popupFirst, popupRows;
    float elapsed, opacity, scrollTarget, moduleScrollTarget, scrollbarGrab;
    long lastFrame, crosshairPreviewStart;

    static final class Slot {
        public final VisualsButton button;
        public final int x, y;
        Slot(VisualsButton button, int x, int y) { this.button = button; this.x = x; this.y = y; }
    }
    MenuLayoutScreen(VisualModule module) {
        super(Component.literal("ToolVisuals")); selectedModule = module;
        if (module != null) category = lastCategory = module.category;
    }
    static Component tr(String key, Object... args) { return UiI18n.tr("toolvisuals." + key, args); }
    boolean noRender() { return selectedModule == VisualModule.NO_RENDER; }
    boolean crosshair() { return selectedModule == VisualModule.CROSSHAIR; }
    boolean denseFilters() { return noRender() && ph < 380; }
    int searchOffset() { return denseFilters() ? 34 : 62; }
    boolean newLayout() { return config.menuAppearance().layout() == MenuAppearance.Layout.NEW; }
    int modulesLeft() { return sidebar ? 162 : 16; }
    int modulesTop() { return py + (sidebar ? 90 : 102); }
    int modulesBottom() { return py + ph - (sidebar ? 18 : 48); }
    int moduleTrack() { return modulesBottom() - modulesTop() - 2; }
    int searchBarTop() { return py + (sidebar ? 54 : ph - 37); }
    int moduleHeight() { return newLayout() ? 52 : 62; }
    int modulePitch() { return moduleHeight() + 8; }

    boolean inCategory(VisualModule module) {
        return category == ModuleCategory.FAVORITES ? config.favorite(module) : module.category == category;
    }

    void fitModulePanel() {
        if (!newLayout() || selectedModule != null || !moduleQuery.isBlank()) return;
        int count = 0;
        for (var module : VisualModule.values()) if (inCategory(module) && config.available(module)) count++;
        int rows = (count + columns - 1) / columns;
        int preferredHeight = modulesTop() - py + rows * modulePitch() + (sidebar ? 18 : 48);
        int fitted = Math.min(ph, Math.max(sidebar ? 310 : 255, preferredHeight));
        py += (ph - fitted) / 2;
        ph = fitted;
    }
    float openingOffset() {
        return config.menuAppearance().opening() == MenuAppearance.Opening.SLIDE ? (1 - opening.value()) * 6 : 0;
    }

    void previewAppearance() { opening.snap(0); }
    void positionWidgets() {
        for (Slot slot : chrome) place(slot, px, py, true);
        if (hudEditorButton != null) hudEditorButton.active = !closing && minecraft.player != null;
        for (Slot slot : modules) {
            place(slot, px, py - Math.round(moduleScroll.value()), true);
            slot.button.visible = slot.button.getY() < modulesBottom() && slot.button.getY() + slot.button.getHeight() > modulesTop();
        }
        for (Slot slot : paneControls) place(slot, paneX, paneTop, selectedModule != null);
        int pitch = noRender() ? OPTION_PITCH : SETTING_PITCH;
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i); row.setX(listX + (row == textSettingField ? 8 : 0)); row.setY(listY + i * pitch - Math.round(scroll.value()));
            row.visible = selectedModule != null && row.getY() < listBottom && row.getY() + row.getHeight() > listY; row.active = !closing;
        }
        if (search != null) { search.setX(paneX + 30); search.setY(paneTop + searchOffset()); }
        if(moduleSearch!=null){moduleSearch.setX(px+modulesLeft()+29);moduleSearch.setY(searchBarTop());moduleSearch.active=!closing;}
        if(feedbackButton!=null){
            feedbackButton.visible=moduleSearch!=null&&!moduleQuery.isBlank()&&moduleIds.isEmpty();
            feedbackButton.active=!closing;
            int cardWidth=Math.min(480,moduleWidth-modulesLeft()-32),cardHeight=Math.min(176,ph-168);
            feedbackButton.setWidth(Math.min(216,cardWidth-32));
            feedbackButton.setHeight(cardHeight<116?26:32);
            feedbackButton.setX(px+modulesLeft()+(moduleWidth-modulesLeft()-cardWidth)/2+16);feedbackButton.setY(py+112+cardHeight-(cardHeight<116?10:14)-feedbackButton.getHeight());
        }
    }
    void place(Slot slot, int x, int y, boolean visible) {
        slot.button.setX(x + slot.x); slot.button.setY(y + slot.y); slot.button.visible = visible; slot.button.active = !closing;
    }
    float maxModuleScroll() {
        int rows = (moduleIds.size() + columns - 1) / columns;
        return Math.max(0, rows * modulePitch() - (modulePitch() - moduleHeight()) - moduleTrack());
    }
    float maxScroll() { return Math.max(0, contentHeight - 8 - (listBottom - listY)); }

    Minecraft client() {
        return minecraft;
    }

    <W extends AbstractWidget> W register(W widget) {
        return addWidget(widget);
    }

    void discard(AbstractWidget widget) {
        removeWidget(widget);
    }

    void reloadMenu() {
        rebuildWidgets();
    }
}
