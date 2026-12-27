package ru.he3hauka.toolvisuals.client.hud.layout;

import java.util.Set;
import ru.he3hauka.toolvisuals.client.config.ClientConfig;
import ru.he3hauka.toolvisuals.client.module.VisualModule;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

enum HudFilter {
    ACTIVE("active"), ALL("all"),
    INFO("summary", INFO_HUD, KEYSTROKES, SESSION_STATS),
    COMBAT("combat", TARGET_HUD, HEALTH_INDICATOR, BOSS_BAR_CUSTOMIZER),
    GEAR("gear", ARMOR_HUD, INVENTORY_HUD, COOLDOWN_HUD),
    EFFECTS("potions", POTION_HUD, BUFF_TRACKER),
    PLAYERS("players", FRIENDS_LIST, CLIENT_LIST, BETTER_NEAR),
    OTHER("other", MUSIC_HUD, KRYPTON_OPTIMIZATION, TOOL_PRESENTS);

    public final String key;
    final Set<VisualModule> modules;

    HudFilter(String key, VisualModule... modules) {
        this.key = key;
        this.modules = Set.of(modules);
    }

    boolean shows(VisualModule module, ClientConfig config) {
        if (!config.available(module)) return false;
        if (this != ACTIVE) return this == ALL || modules.contains(module);
        if (!config.active(module)) return false;
        return switch (module) {
            case KRYPTON_OPTIMIZATION -> config.flag(KRYPTON_STATISTICS);
            case BUFF_TRACKER -> config.flag(BUFF_HUD);
            case TOOL_PRESENTS -> config.flag(PRESENTS_HUD);
            default -> true;
        };
    }
}
