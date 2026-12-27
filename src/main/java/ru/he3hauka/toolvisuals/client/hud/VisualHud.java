package ru.he3hauka.toolvisuals.client.hud;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.crosshair.DynamicCrosshair;
import ru.he3hauka.toolvisuals.client.friends.ui.FriendsListHud;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPanels;
import ru.he3hauka.toolvisuals.client.hud.layout.HudStyle;
import ru.he3hauka.toolvisuals.client.gui.render.UiSprites;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.hud.armor.ArmorHud;
import ru.he3hauka.toolvisuals.client.hud.cooldown.CooldownHud;
import ru.he3hauka.toolvisuals.client.hud.health.HealthIndicator;
import ru.he3hauka.toolvisuals.client.hud.info.InfoHudPanel;
import ru.he3hauka.toolvisuals.client.hud.inventory.InventoryHud;
import ru.he3hauka.toolvisuals.client.hud.layout.HudEditorScreen;
import ru.he3hauka.toolvisuals.client.hud.layout.HudElement;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPlacement;
import ru.he3hauka.toolvisuals.client.hud.modules.ModuleListLimit;
import ru.he3hauka.toolvisuals.client.hud.modules.ModuleListOrder;
import ru.he3hauka.toolvisuals.client.hud.near.BetterNearHud;
import ru.he3hauka.toolvisuals.client.hud.agents.HudAgents;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.PerformanceAnalyzer;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.PerformanceAnalyzer.Part;
import ru.he3hauka.toolvisuals.client.hud.tab.ExtraTab;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.music.ui.MusicHud;
import ru.he3hauka.toolvisuals.client.nameprotect.NameProtect;
import ru.he3hauka.toolvisuals.client.optimization.Optimizations;
import ru.he3hauka.toolvisuals.client.optimization.network.ui.KryptonHud;
import ru.he3hauka.toolvisuals.client.potion.ui.BuffTrackerHud;
import ru.he3hauka.toolvisuals.client.presents.ui.PresentsHud;
import ru.he3hauka.toolvisuals.client.pvp.ShieldStatus;
import ru.he3hauka.toolvisuals.client.pvp.SmartAim;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.client.session.ui.SessionStatsHud;
import ru.he3hauka.toolvisuals.client.social.presence.ui.ClientListHud;
import ru.he3hauka.toolvisuals.client.waypoint.WorldLabels;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class VisualHud {
    private static final float MODULE_TEXT_SCALE = 1.25f;
    private static final int MODULE_HEIGHT = 26, MODULE_GAP = 1;
    private static final UiPalette DARK = new UiPalette(0), LIGHT = new UiPalette(1);
    private record ModuleChip(String label, float width) {}
    private static List<ModuleChip> moduleChips = List.of();
    private static long moduleRevision = -1;
    private static float moduleDensity;
    private static String moduleUser = "";
    public static void draw(GuiGraphicsExtractor graphics) {
        if(ReplayScope.active())return;
        var client = Minecraft.getInstance();
        if (client.player == null || !HudPlacement.preview() && (client.gui.screen() instanceof HudEditorScreen
                || ExtraTab.showing() || client.gui.hud.isHidden() || NoRender.hides(RenderOption.ALL_HUD))) return;
        var config = ToolVisualsClient.CONFIG;
        var palette = config.lightTheme() ? LIGHT : DARK;
        if (!HudPlacement.preview()) WorldLabels.draw(graphics, palette);
        if (!HudPlacement.preview() || HudPlacement.show(TOOL_PRESENTS)) PresentsHud.draw(graphics, palette);
        if (!HudPlacement.preview()) {
            ru.he3hauka.toolvisuals.client.replay.video.ClipRecorder.indicator(graphics);
            SmartAim.draw(graphics);
            ShieldStatus.draw(graphics, palette);
        }
        ExtraHud.draw(graphics, palette);
        if(HudPlacement.show(HEALTH_INDICATOR))HealthIndicator.draw(graphics,palette);
        if (HudPlacement.show(COOLDOWN_HUD)) CooldownHud.draw(graphics,palette);
        if (HudPlacement.show(BUFF_TRACKER)) BuffTrackerHud.draw(graphics,palette);
        if (HudPlacement.show(FRIENDS_LIST)) FriendsListHud.draw(graphics,palette);
        if (HudPlacement.show(BETTER_NEAR)) {
            long radar = PerformanceAnalyzer.start();
            BetterNearHud.draw(graphics, palette);
            PerformanceAnalyzer.end(Part.BetterNear, radar);
        }
        if (HudPlacement.show(CLIENT_LIST)) ClientListHud.draw(graphics,palette);
        if (HudPlacement.show(SESSION_STATS)) SessionStatsHud.draw(graphics,palette);
        if (HudPlacement.show(KRYPTON_OPTIMIZATION)) KryptonHud.draw(graphics,palette);
        if (HudPlacement.show(MUSIC_HUD)) MusicHud.draw(graphics,palette);
        if (HudPlacement.show(INVENTORY_HUD)) InventoryHud.draw(graphics, palette);
        if (HudPlacement.show(INFO_HUD)) {
            float scale = config.number(HUD_SCALE) / client.getWindow().getGuiScale();
            graphics.pose().pushMatrix(); graphics.pose().scale(scale, scale);
            InfoHudPanel.draw(graphics,client,config,palette);
            if (config.flag(HUD_MODULES)) {
                int right = Math.round(graphics.guiWidth() / scale) - 12, y = 12;
                var active = modules(graphics);
                int maximum = Math.max(1, (int)((graphics.guiHeight() / scale - 24 + MODULE_GAP) / (MODULE_HEIGHT + MODULE_GAP)));
                var layout=ModuleListLimit.layout(active.size(),(int)config.value(HUD_MODULE_LIMIT),maximum);
                int shown=layout.shown();
                float listWidth = 1;
                for (int i = 0; i < shown; i++) listWidth = Math.max(listWidth, active.get(i).width);
                if (shown < active.size()) listWidth = Math.max(listWidth, UiPaint.textWidth(graphics, "+" + (active.size() - shown), MODULE_TEXT_SCALE) + 16);
                int lines = shown + (shown < active.size() ? 1 : 0);
                HudPlacement.place(graphics, HudElement.MODULES, right - listWidth, y, listWidth, Math.max(MODULE_HEIGHT, lines * (MODULE_HEIGHT + MODULE_GAP) - MODULE_GAP));
                for (int i = 0; i < shown; i++) {
                    var module = active.get(i);
                    moduleChip(graphics, module.label, module.width, right, y, palette, false);
                    y += MODULE_HEIGHT + MODULE_GAP;
                }
                if (shown < active.size()) {
                    String more = "+" + (active.size() - shown);
                    moduleChip(graphics, more, UiPaint.textWidth(graphics, more, MODULE_TEXT_SCALE) + 16, right, y, palette, true);
                }
                graphics.pose().popMatrix();
            }
            graphics.pose().popMatrix();
        }
        if (HudPlacement.show(ARMOR_HUD)) ArmorHud.draw(graphics, palette);
        HudPanels.finish(graphics);
        if (!HudPlacement.preview() && config.active(AGENTS)) {
            long agents = PerformanceAnalyzer.start();
            HudAgents.draw(graphics);
            PerformanceAnalyzer.end(Part.Agents, agents);
        }
    }

    private static List<ModuleChip> modules(GuiGraphicsExtractor graphics) {
        var config = ToolVisualsClient.CONFIG;
        float density = UiSprites.pixelsPerUnit(graphics);
        String user = Minecraft.getInstance().getUser().getName();
        if (!Optimizations.enabled(OPT_FAST_HUD) || moduleRevision != config.revision()
                || moduleDensity != density || !moduleUser.equals(user)) {
            var active = Arrays.stream(VisualModule.values()).filter(config::active).toList();
            var widths = new EnumMap<VisualModule, Float>(VisualModule.class);
            for (var module : active) widths.put(module, UiPaint.textWidth(graphics, module.title, MODULE_TEXT_SCALE));
            moduleChips = ModuleListOrder.sort(active, (int)config.value(HUD_MODULE_ORDER), widths::get).stream()
                    .map(module -> new ModuleChip(NameProtect.text(module.title), widths.get(module) + 16)).toList();
            moduleRevision = config.revision(); moduleDensity = density; moduleUser = user;
        }
        return moduleChips;
    }

    private static void moduleChip(GuiGraphicsExtractor graphics, String label, float width, float right, float y, UiPalette palette, boolean overflow) {
        HudPanels.panel(graphics, right - width, y, width, MODULE_HEIGHT, 4, palette.hudPanel);
        if(HudPanels.style(HudElement.MODULES).preset()==HudStyle.Preset.GLASS)
            UiPaint.rounded(graphics,right-4,y+6,2,MODULE_HEIGHT-12,1,palette.accent);
        UiPaint.baseline(graphics, label, right - width + 8, UiPaint.textBaseline(graphics, y, MODULE_HEIGHT, MODULE_TEXT_SCALE),
                MODULE_TEXT_SCALE, overflow ? palette.muted : UiPalette.mix(palette.accentText, palette.text, .4f), 1);
    }

    public static void crosshair(GuiGraphicsExtractor graphics) {
        var client = Minecraft.getInstance();
        if (client.player == null || !client.options.getCameraType().isFirstPerson() || client.player.isSpectator()
                || client.gui.hud.isHidden() || client.gui.screen() != null) return;
        var config = ToolVisualsClient.CONFIG;
         
        float inverse = 1f / client.getWindow().getGuiScale();
        graphics.pose().pushMatrix(); graphics.pose().scale(inverse, inverse);
        float x = graphics.guiWidth() / inverse / 2, y = graphics.guiHeight() / inverse / 2;
        long crosshair = PerformanceAnalyzer.start();
        DynamicCrosshair.draw(graphics, x, y, client.player);
        PerformanceAnalyzer.end(Part.Crosshair, crosshair);
        graphics.pose().popMatrix();
    }
}
