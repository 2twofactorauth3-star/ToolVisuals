package ru.he3hauka.toolvisuals.client.module;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.OPTIMIZATION;

final class PerformanceSettings {
    static SettingSpec find(String key) {
        return switch (key) {
            case "OPT_SMART_BLUR", "OPT_SMART_RADAR", "OPT_ARMOR_LOD", "OPT_SMART_SHADOWS",
                    "OPT_MASS_PVP", "OPT_ANIMATION_PRELOAD" -> new SettingSpec(OPTIMIZATION, true);
            case "OPT_MASS_THRESHOLD" -> new SettingSpec(OPTIMIZATION, 5, 50, 1, 12);
            case "OPT_PERFORMANCE_ANALYZER" -> new SettingSpec(OPTIMIZATION, false);
            default -> null;
        };
    }
}
