package ru.he3hauka.toolvisuals.client.config;

import java.util.List;
import java.util.Map;
import java.util.Set;
import ru.he3hauka.toolvisuals.client.chat.layout.ChatSize;
import ru.he3hauka.toolvisuals.client.config.color.ColorStyle;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPosition;
import ru.he3hauka.toolvisuals.client.hud.layout.HudStyle;

final class ConfigSnapshot {
    public boolean noRenderEnabled;
    public int menuBindingVersion;
    public boolean lightTheme;
    public MenuAppearance menuAppearance;
    public boolean customTitleMenu;
    public ChatSize chatSize;
    public String uiLanguage;
    public String nickname;
    public String protectedName;
    public String autoWinMessage, autoLoseMessage;
    public Set<String> hidden;
    public Set<String> modules;
    public int moduleDefaultsVersion;
    public int customHandVersion;
    public boolean kryptonModuleMigrated;
    public Map<String, Double> values;
    public Map<String, HudPosition> hudPositions;
    public Map<String, Double> hudScales;
    public HudStyle.Theme hudTheme;
    public Set<String> hudLocks;
    public HudPosition hudEditorToolbar;
    public List<String> pvpBlockedCommands;
    public Set<String> favorites;
    public Map<String,ColorStyle> colors;
    public List<String> crosshairDesign;
    public String cosmeticAppearance;
    public Map<String, Integer> itemHighlights;
}
