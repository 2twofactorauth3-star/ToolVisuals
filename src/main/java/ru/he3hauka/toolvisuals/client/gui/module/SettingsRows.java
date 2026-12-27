package ru.he3hauka.toolvisuals.client.gui.module;

import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.animation.death.DeathAscension;
import ru.he3hauka.toolvisuals.client.animation.ui.EmoteWheelScreen;
import ru.he3hauka.toolvisuals.client.cape.ui.CapeEditorScreen;
import ru.he3hauka.toolvisuals.client.chat.reply.ReplyPresets;
import ru.he3hauka.toolvisuals.client.config.*;
import ru.he3hauka.toolvisuals.client.config.color.ColorSettings;
import ru.he3hauka.toolvisuals.client.connection.policy.ClientFeature;
import ru.he3hauka.toolvisuals.client.cosmetic.accessory.ui.CosmeticsScreen;
import ru.he3hauka.toolvisuals.client.cosmetic.outfit.ui.OutfitScreen;
import ru.he3hauka.toolvisuals.client.crosshair.CrosshairPainter;
import ru.he3hauka.toolvisuals.client.crosshair.ui.CrosshairEditorScreen;
import ru.he3hauka.toolvisuals.client.friends.ui.FriendsScreen;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.hud.layout.HudEditorScreen;
import ru.he3hauka.toolvisuals.client.items.dropprotect.DropCategory;
import ru.he3hauka.toolvisuals.client.keybinds.ui.KeybindsScreen;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.client.minigame.MiniGamesClient;
import ru.he3hauka.toolvisuals.client.module.ModuleCategory;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.music.MusicClient;
import ru.he3hauka.toolvisuals.client.navigation.gps.ui.GpsScreen;
import ru.he3hauka.toolvisuals.client.player.FakePlayer;
import ru.he3hauka.toolvisuals.client.presents.ToolPresents;
import ru.he3hauka.toolvisuals.client.pvp.TotemCounter;
import ru.he3hauka.toolvisuals.client.pvp.ui.PvPCommandsScreen;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;
import ru.he3hauka.toolvisuals.client.replay.ui.ReplayLibraryScreen;
import ru.he3hauka.toolvisuals.client.session.SessionStats;
import ru.he3hauka.toolvisuals.client.social.presence.ui.ClientBrowserScreen;
import ru.he3hauka.toolvisuals.client.sound.SoundCustomizer;
import ru.he3hauka.toolvisuals.client.sound.ui.SoundLibraryScreen;
import ru.he3hauka.toolvisuals.client.utility.chat.ui.ChatToolsScreen;
import ru.he3hauka.toolvisuals.client.voice.ui.VoiceChatScreen;
import ru.he3hauka.toolvisuals.client.waypoint.ui.WaypointsScreen;
import static ru.he3hauka.toolvisuals.client.gui.module.VisualsButton.Kind.*;

final class SettingsRows {
    private final VisualsScreen ui;

    SettingsRows(VisualsScreen ui) {
        this.ui = ui;
    }

    void refreshRows() {
        if (ui.textSettingField != null && ui.textSettingField.isFocused()) ui.setFocused(null);
        ui.textSettingField = null;
        ui.rows.forEach(ui::discard); ui.rows.clear(); ui.choices.closeChoice();
        ui.listX = ui.paneX; ui.listWidth = ui.paneWidth; ui.listY = ui.paneTop + (ui.noRender() ? ui.denseFilters() ? 106 : 172 : ui.crosshair() ? ui.ph < 380 ? 110 : 180 : 68); ui.listBottom = ui.paneBottom - 42;
        if (ui.noRender()) {
            String needle = ui.query.strip().toLowerCase(Locale.ROOT);
            ui.filtered = Arrays.stream(RenderOption.values()).filter(ui.config::available).filter(option -> ui.filter == null || option.category == ui.filter)
                    .filter(option -> needle.isEmpty() || option.id.contains(needle)
                            || option.label().getString().toLowerCase(Locale.ROOT).contains(needle)
                            || option.description().getString().toLowerCase(Locale.ROOT).contains(needle)).toList();
            for (RenderOption option : ui.filtered) ui.rows.add(ui.register(new VisualsButton(0, 0, ui.paneWidth - 8, 32,
                    option.label(), OPTION, null, option.description(), () -> ui.config.toggle(option), () -> ui.config.selected(option))));
            ui.contentHeight = ui.rows.size() * ui.OPTION_PITCH;
        } else {
            if(ui.selectedModule==VisualModule.SOUND_CUSTOMIZER)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.sound_library.open"),CHIP,UiPaint.Icon.SETTINGS,Component.empty(),()->ui.client().gui.setScreen(new SoundLibraryScreen(ui)),null)));
            if(ui.selectedModule==VisualModule.GPS)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.gps.manage"),CHIP,UiPaint.Icon.SETTINGS,Component.empty(),()->ui.client().gui.setScreen(new GpsScreen(ui)),null)));
            if(ui.selectedModule==VisualModule.MINI_GAMES)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.minigames.open"),CHIP,UiPaint.Icon.WORLD,Component.empty(),()->MiniGamesClient.open(ui),null)));
            if((ui.selectedModule==VisualModule.CAPES||ui.selectedModule==VisualModule.COSMETICS)&&ui.config.available(ClientFeature.OUTFITS))ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.outfits.title"),CHIP,UiPaint.Icon.STAR,Component.empty(),()->ui.client().gui.setScreen(new OutfitScreen(ui)),null)));
            if(ui.selectedModule==VisualModule.CLIENT_LIST)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.client_list.open"),CHIP,UiPaint.Icon.PLAYER,Component.empty(),()->ui.client().gui.setScreen(new ClientBrowserScreen(ui)),null)));
            if(ui.selectedModule==VisualModule.SESSION_STATS)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.session.reset"),GHOST,UiPaint.Icon.RESET,Component.empty(),SessionStats::reset,null)));
            if(ui.selectedModule==VisualModule.MUSIC_HUD)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.music.open"),CHIP,UiPaint.Icon.MUSIC,Component.empty(),()->MusicClient.open(ui),null)));
            if(ui.selectedModule==VisualModule.KEYBINDS)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.keybinds.open"),CHIP,UiPaint.Icon.KEYBOARD,Component.empty(),()->ui.client().gui.setScreen(new KeybindsScreen(ui)),null)));
            if (ui.selectedModule == VisualModule.OPTIMIZATION) {
                ui.rows.add(ui.register(new VisualsButton(0, 0, ui.paneWidth - 8, 44,
                        UiI18n.tr("toolvisuals.tune.open"), CHIP, UiPaint.Icon.SETTINGS, Component.empty(),
                        () -> ui.client().gui.setScreen(new ru.he3hauka.toolvisuals.client.optimization.benchmark.BenchmarkScreen(ui)), null)));
            }
            if(ui.selectedModule==VisualModule.REPLAY)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.replay.open"),CHIP,UiPaint.Icon.CAMERA,Component.empty(),()->ui.client().gui.setScreen(new ReplayLibraryScreen(ui)),null)));
            if(ui.selectedModule==VisualModule.VOICE_CHAT)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.voice.open"),CHIP,UiPaint.Icon.SETTINGS,Component.empty(),()->ui.client().gui.setScreen(new VoiceChatScreen(ui)),null)));
            if(ui.selectedModule==VisualModule.COSMETICS)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.cosmetics.open"),CHIP,UiPaint.Icon.PLAYER,Component.empty(),()->ui.client().gui.setScreen(new CosmeticsScreen(ui)),null)));
            if(ui.selectedModule==VisualModule.COSMETICS)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.cloud.appearance"),CHIP,UiPaint.Icon.PLAYER,Component.empty(),()->ui.client().gui.setScreen(new ru.he3hauka.toolvisuals.client.cloud.CloudScreen(ui,false)),null)));
            if(ui.selectedModule==VisualModule.CAPES)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.capes.open"),CHIP,UiPaint.Icon.RENDER,Component.empty(),()->ui.client().gui.setScreen(new CapeEditorScreen(ui)),null)));
            if(ui.crosshair())ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,UiI18n.tr("toolvisuals.editor.draw_open"),CHIP,UiPaint.Icon.RENDER,Component.empty(),()->ui.client().gui.setScreen(new CrosshairEditorScreen(ui)),null)));
            if(ui.selectedModule!=null&&ui.selectedModule.category==ModuleCategory.HUD&&ui.config.available(ClientFeature.HUD_EDITOR))ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("utility.hud_preview"),CHIP,UiPaint.Icon.HUD,Component.empty(),()->ui.client().gui.setScreen(new HudEditorScreen(ui)),null)));
            if (ui.selectedModule == VisualModule.NAME_PROTECT) {
                ui.textSettingField = ui.register(ui.widgets.new SettingTextField(null)); ui.rows.add(ui.textSettingField);
            }
            if(ui.selectedModule==VisualModule.CHAT_TABS||ui.selectedModule==VisualModule.STREAMER_MODE)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr(ui.selectedModule==VisualModule.CHAT_TABS?"utility.chat":"utility.privacy_names"),CHIP,UiPaint.Icon.SETTINGS,Component.empty(),()->ui.client().gui.setScreen(new ChatToolsScreen(ui,ui.selectedModule==VisualModule.STREAMER_MODE)),null)));
            if(ui.selectedModule==VisualModule.ANIMATIONS) {
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("emotes.open"),CHIP,UiPaint.Icon.PLAYER,Component.empty(),()->{ui.config.setActive(VisualModule.ANIMATIONS,true);ui.client().gui.setScreen(new EmoteWheelScreen(ui));},null)));
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("emotes.solo_key",ToolVisualsClient.emoteKey.getTranslatedKeyMessage()),CHIP,UiPaint.Icon.KEYBOARD,Component.empty(),()->ui.client().gui.setScreen(new KeyBindsScreen(ui,ui.client().options)),null)));
                var pairKey=ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("emotes.pair_key",ToolVisualsClient.pairedEmoteKey.getTranslatedKeyMessage()),CHIP,UiPaint.Icon.KEYBOARD,Component.empty(),()->ui.client().gui.setScreen(new KeyBindsScreen(ui,ui.client().options)),null));
                pairKey.setTooltip(Tooltip.create(ui.tr("emotes.pair_key_hint")));ui.rows.add(pairKey);
            }
            if(ui.selectedModule==VisualModule.FRIENDS_LIST)ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("friends.list_profiles"),CHIP,UiPaint.Icon.PLAYER,ui.tr("friends.list_sync_hint"),()->ui.client().gui.setScreen(new FriendsScreen(ui)),null)));
            if (ui.selectedModule == VisualModule.TOOL_PRESENTS && ui.config.available(VisualSetting.PRESENTS_SERVER))
                ui.rows.add(ui.register(ui.widgets.new ChoiceButton(VisualSetting.PRESENTS_SERVER)));
            for (VisualSetting setting : VisualSetting.values()) {
                if (setting.module != ui.selectedModule || setting == VisualSetting.PRESENTS_SERVER || !ui.config.available(setting)) continue;
                if (ui.selectedModule == VisualModule.DROP_PROTECT && !DropCategory.visible(ui.config, setting)) continue;
                if(setting==VisualSetting.ZOOM_FACTOR&&ui.config.value(VisualSetting.ZOOM_RANGE_MODE)!=2
                        ||setting==VisualSetting.ZOOM_DISTANCE&&ui.config.value(VisualSetting.ZOOM_RANGE_MODE)!=1)continue;
                if (ui.crosshair() && !CrosshairPainter.visibleSetting(setting)) continue;
                if (ColorSettings.contains(setting)) ui.rows.add(ui.register(ui.widgets.new ColorButton(setting)));
                else if (setting.kind == VisualSetting.Kind.NUMBER) ui.rows.add(ui.register(ui.widgets.new SettingSlider(setting)));
                else if (setting.kind == VisualSetting.Kind.BOOLEAN) ui.rows.add(ui.register(new VisualsButton(0, 0, ui.paneWidth - 8, 50,
                        setting.label(), OPTION, null, Component.empty(), () -> {
                            ui.config.setValue(setting, ui.config.flag(setting) ? 0 : 1);
                            if (ui.crosshair()) refreshCrosshairRows();
                        }, () -> ui.config.flag(setting))));
                else {
                    ui.rows.add(ui.register(ui.widgets.new ChoiceButton(setting)));
                    if (ui.choices.replySetting(setting) && (int)ui.config.value(setting) == ReplyPresets.CUSTOM) {
                        ui.textSettingField = ui.register(ui.widgets.new SettingTextField(setting));
                        ui.rows.add(ui.textSettingField);
                    }
                }
            }
            if (ui.selectedModule == VisualModule.FAKE_PLAYER) {
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("fake_player.spawn"),CHIP,UiPaint.Icon.PLUS,Component.empty(),
                        () -> { ui.config.setActive(VisualModule.FAKE_PLAYER,true);FakePlayer.spawn(ui.client()); },null)));
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("fake_player.remove"),GHOST,UiPaint.Icon.CLOSE,Component.empty(),
                        FakePlayer::remove,null)));
            }
            if (ui.selectedModule == VisualModule.PVP_SAVE)
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("pvp_commands.open",ui.config.pvpBlockedCommands().size()),CHIP,UiPaint.Icon.SETTINGS,Component.empty(),
                        () -> ui.client().gui.setScreen(new PvPCommandsScreen(ui)),null)));
            if (ui.selectedModule == VisualModule.WAYPOINTS)
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("waypoints.manage"),CHIP,UiPaint.Icon.WORLD,Component.empty(),
                        () -> ui.client().gui.setScreen(new WaypointsScreen(ui)),null)));
            if(ui.selectedModule==VisualModule.TOOL_PRESENTS) {
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("presents.recalculate"),CHIP,UiPaint.Icon.WORLD,ui.tr("presents.route_hint"),
                        ToolPresents::recalculate,null)));
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("presents.reset"),GHOST,UiPaint.Icon.RESET,Component.empty(),
                        () -> ui.client().gui.setScreen(new ConfirmScreen(confirmed->{
                            if(confirmed)ToolPresents.reset();
                            ui.client().gui.setScreen(ui);
                        },ui.tr("presents.reset"),ui.tr("presents.reset_confirm"))),null)));
            }
            if(ui.selectedModule==VisualModule.DEATH_ASCENSION)
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("death.preview"),CHIP,UiPaint.Icon.RENDER,Component.empty(),
                        ()->{ui.config.setActive(VisualModule.DEATH_ASCENSION,true);DeathAscension.preview();},null)));
            if (ui.selectedModule == VisualModule.TOTEM_POP_COUNTER)
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("totem.clear"),GHOST,UiPaint.Icon.RESET,Component.empty(),
                        TotemCounter::clear,null)));
            if (ui.selectedModule == VisualModule.SOUND_CUSTOMIZER)
                for(var channel:SoundCustomizer.Channel.values()) {
                    var preview=new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("sounds.preview_"+channel.name().toLowerCase(Locale.ROOT)),CHIP,UiPaint.Icon.RENDER,Component.empty(),
                            () -> SoundCustomizer.play(channel,true,1),null);
                    preview.muteClick=true;ui.rows.add(ui.register(preview));
                }
            if (ui.selectedModule == VisualModule.CHANGE_HAND || ui.selectedModule == VisualModule.ELYTRA_SWAP || ui.selectedModule == VisualModule.FAKE_PLAYER || ui.selectedModule == VisualModule.TAPE_MOUSE
                    || ui.selectedModule == VisualModule.FREE_LOOK && ui.config.value(VisualSetting.FREE_LOOK_MODE) != 0) {
                var key = ui.selectedModule == VisualModule.CHANGE_HAND ? ToolVisualsClient.changeHandKey
                        : ui.selectedModule == VisualModule.ELYTRA_SWAP ? ToolVisualsClient.elytraSwapKey
                        : ui.selectedModule == VisualModule.TAPE_MOUSE ? ToolVisualsClient.tapeMouseKey
                        : ui.selectedModule == VisualModule.FREE_LOOK ? ToolVisualsClient.freeLookKey : ToolVisualsClient.fakePlayerKey;
                ui.rows.add(ui.register(new VisualsButton(0,0,ui.paneWidth-8,44,ui.tr("action.key",key.getTranslatedKeyMessage()),CHIP,UiPaint.Icon.KEYBOARD,Component.empty(),
                        () -> ui.client().gui.setScreen(new KeyBindsScreen(ui,ui.client().options)),null)));
            }
            ui.contentHeight = ui.rows.size() * ui.SETTING_PITCH;
        }
        ui.scrollTarget = 0; ui.scroll.snap(0); ui.positionWidgets();
    }
    void refreshCrosshairRows() {
        float old = ui.scrollTarget;
        refreshRows(); ui.scrollTarget = Math.clamp(old, 0, ui.maxScroll()); ui.scroll.snap(ui.scrollTarget); ui.positionWidgets();
    }
}
