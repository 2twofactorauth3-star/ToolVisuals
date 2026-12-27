package ru.he3hauka.toolvisuals.client.gui.module;

import java.util.List;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.armor.ui.ArmorSettingsScreen;
import ru.he3hauka.toolvisuals.client.auction.ui.AuctionScreen;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.config.ui.ConfigScreen;
import ru.he3hauka.toolvisuals.client.connection.policy.ClientFeature;
import ru.he3hauka.toolvisuals.client.friends.ui.FriendsScreen;
import ru.he3hauka.toolvisuals.client.gui.render.UiFont;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.widget.CenteredEditBox;
import ru.he3hauka.toolvisuals.client.hand.ui.HandSettingsScreen;
import ru.he3hauka.toolvisuals.client.items.highlight.ui.ItemHighlightsScreen;
import ru.he3hauka.toolvisuals.client.module.ModuleCategory;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.render.filter.RenderCategory;
import ru.he3hauka.toolvisuals.client.render.vignette.ui.DamageVignetteScreen;
import ru.he3hauka.toolvisuals.client.search.ModuleSearch;
import ru.he3hauka.toolvisuals.client.sound.SoundCustomizer;
import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

final class ModuleNavigation {
    private final VisualsScreen ui;

    ModuleNavigation(VisualsScreen ui) {
        this.ui = ui;
    }

    void selectCategory(ModuleCategory next) {
        if (next == ModuleCategory.CONFIGS) { ui.client().gui.setScreen(new ConfigScreen(ui)); return; }
        if (next == ModuleCategory.FRIENDS) {
            if (ui.config.available(ClientFeature.FRIENDS)) ui.client().gui.setScreen(new FriendsScreen(ui));
            return;
        }
        ui.category = ui.lastCategory = next; ui.selectedModule = null; ui.filter = null;
        ui.moduleQuery="";
        ui.moduleScrollTarget = 0; ui.moduleScroll.snap(0); ui.reloadMenu();
    }
    void buildModules() {
        int cardWidth = (ui.moduleWidth - ui.modulesLeft() - 20 - (ui.columns - 1) * 10) / ui.columns, index = 0;
        for (VisualModule module : ui.moduleQuery.isBlank()?List.of(VisualModule.values()):ModuleSearch.find(ui.moduleQuery)) {
            if (!ui.config.available(module)) continue;
            if (ui.moduleQuery.isBlank() && !ui.inCategory(module)) continue;
            int x = ui.modulesLeft() + 2 + index % ui.columns * (cardWidth + 10);
            int y = ui.modulesTop() - ui.py + 2 + index / ui.columns * ui.modulePitch();
            int actionSize = ui.newLayout() ? 22 : 25;
            var button = ui.header.add(ui.modules, x, y, cardWidth - ui.MODULE_ACTION_WIDTH, ui.moduleHeight(), Component.literal(module.title), MODULE, null,
                    module.description(), () -> toggleModule(module), () -> ui.config.active(module));
            ui.moduleIds.put(button, module);
            button.muteClick = module == VisualModule.SOUND_CUSTOMIZER;
            ui.header.add(ui.modules, x + cardWidth - 30, y + 4, actionSize, actionSize, ui.tr("module.settings"), ICON, UiPaint.Icon.SETTINGS,
                    ui.tr("module.settings"), () -> ui.openSettings(module), () -> ui.selectedModule == module);
            ui.header.add(ui.modules, x + cardWidth - 30, y + ui.moduleHeight() - actionSize - 4, actionSize, actionSize, ui.tr("favorites.toggle"), ICON, UiPaint.Icon.STAR,
                    ui.tr(ui.config.favorite(module) ? "favorites.remove" : "favorites.add"), () -> {
                        ui.config.toggleFavorite(module); ui.reloadMenu();
                    }, () -> ui.config.favorite(module));
            index++;
        }
        ui.moduleScrollTarget = Math.clamp(ui.moduleScrollTarget, 0, ui.maxModuleScroll());
        if (ui.moduleScroll.value() > ui.maxModuleScroll()) ui.moduleScroll.snap(ui.moduleScrollTarget);
    }
    void openSettings(VisualModule module) {
        if (!ui.config.available(module)) return;
        if (module == VisualModule.ITEM_HIGHLIGHTS) { ui.client().gui.setScreen(new ItemHighlightsScreen(ui)); return; }
        if(module==VisualModule.CUSTOM_HAND){ui.client().gui.setScreen(new HandSettingsScreen(ui));return;}
        if (module == VisualModule.DAMAGE_VIGNETTE) {
            ui.client().gui.setScreen(new DamageVignetteScreen(ui));return;
        }
        if (module == VisualModule.ARMOR_HUD || module == VisualModule.ARMOR_COLOR) {
            ui.client().gui.setScreen(new ArmorSettingsScreen(ui, module == VisualModule.ARMOR_COLOR)); return;
        }
        if (module == VisualModule.AUCTION_HELPER) { ui.client().gui.setScreen(new AuctionScreen(ui)); return; }
        if (ui.selectedModule == module) { closeSettings(); return; }
        ui.selectedModule = module; ui.scroll.snap(0); ui.scrollTarget = 0; ui.paneOpening.snap(0); ui.query = ""; ui.filter = null; ui.reloadMenu();
    }
    void toggleModule(VisualModule module) {
        boolean enabled = !ui.config.active(module), sound = ui.config.active(VisualModule.SOUND_CUSTOMIZER);
        if(sound)SoundCustomizer.module(enabled);
        ui.config.setActive(module, enabled);
        if(!sound&&module==VisualModule.SOUND_CUSTOMIZER&&enabled)SoundCustomizer.module(true);
        if (enabled && module == VisualModule.TOOL_PRESENTS && ui.config.active(module)
                && ui.config.value(VisualSetting.PRESENTS_SERVER) == 0 && ui.selectedModule != module) ui.openSettings(module);
    }
    void closeSettings() { ui.selectedModule = null; ui.draggingScroll = false; ui.scrollTarget = 0; ui.scroll.snap(0); ui.reloadMenu(); }
    void buildPane() {
        ui.header.add(ui.paneControls, ui.paneWidth - 30, 0, 26, 26, ui.tr("ui.back"), ICON, UiPaint.Icon.BACK,
                ui.tr("ui.back"), this::closeSettings, null);
        var masterToggle=ui.header.add(ui.paneControls, ui.paneWidth - 72, 0, 34, 26, Component.literal(ui.selectedModule.title), SWITCH, null,
                ui.tr("master_hint"), () -> toggleModule(ui.selectedModule), () -> ui.config.active(ui.selectedModule));
        masterToggle.moduleSound=true;masterToggle.muteClick=ui.selectedModule==VisualModule.SOUND_CUSTOMIZER;
        if (ui.noRender()) {
            ui.search = ui.register(new CenteredEditBox(UiFont.get(), 0, 0, ui.paneWidth - 68, 30, ui.tr("search")));
            ui.search.setBordered(false); ui.search.setTextShadow(false); ui.search.setMaxLength(100); ui.search.setValue(ui.query);
            ui.search.setResponder(text -> { ui.query = text; ui.settings.refreshRows(); });
            ui.header.add(ui.paneControls, ui.paneWidth - 30, ui.searchOffset() + 3, 22, 24, ui.tr("ui.clear_search"), ICON, UiPaint.Icon.CLOSE,
                    ui.tr("ui.clear_search"), () -> ui.search.setValue(""), null);
            int groupColumns = ui.denseFilters() ? 6 : 3, groupWidth = (ui.paneWidth - (groupColumns - 1) * 4) / groupColumns;
            for (int i = 0; i <= RenderCategory.values().length; i++) {
                RenderCategory next = i == 0 ? null : RenderCategory.values()[i - 1];
                var label = next == null ? ui.tr("ui.all") : next.label();
                var icon = !ui.denseFilters() || next == null ? null : switch (next) {
                    case WORLD -> UiPaint.Icon.WORLD;
                    case ENTITIES -> UiPaint.Icon.PLAYER;
                    case EFFECTS -> UiPaint.Icon.RENDER;
                    case CAMERA -> UiPaint.Icon.CAMERA;
                    case HUD -> UiPaint.Icon.HUD;
                };
                ui.header.add(ui.paneControls, i % groupColumns * (groupWidth + 4), (ui.denseFilters() ? 72 : 104) + i / groupColumns * 29, groupWidth, 26,
                        label, icon == null ? CHIP : ICON, icon, label,
                        () -> { ui.filter = next; ui.settings.refreshRows(); }, () -> ui.filter == next);
            }
            int actionWidth = (ui.paneWidth - 8) / 3;
            ui.header.add(ui.paneControls, 0, ui.paneBottom - ui.paneTop - 26, actionWidth, 26, ui.tr("ui.hide"), GHOST, null,
                    ui.tr("ui.bulk_hide"), () -> ui.config.setSelected(ui.filtered, true), null);
            ui.header.add(ui.paneControls, actionWidth + 4, ui.paneBottom - ui.paneTop - 26, actionWidth, 26, ui.tr("ui.show"), GHOST, null,
                    ui.tr("ui.bulk_show"), () -> ui.config.setSelected(ui.filtered, false), null);
            ui.header.add(ui.paneControls, (actionWidth + 4) * 2, ui.paneBottom - ui.paneTop - 26, actionWidth, 26, ui.tr("reset"), GHOST, null,
                    ui.tr("ui.reset_hint"), () -> ui.config.reset(ui.selectedModule), null);
        } else {
            ui.search = null;
            ui.header.add(ui.paneControls, 0, ui.paneBottom - ui.paneTop - 26, ui.paneWidth, 26, ui.tr("reset"), GHOST, UiPaint.Icon.RESET,
                    Component.empty(), () -> { ui.config.reset(ui.selectedModule); ui.settings.refreshRows(); }, null);
        }
        ui.settings.refreshRows();
    }
}
