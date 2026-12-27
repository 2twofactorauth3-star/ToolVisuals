package ru.he3hauka.toolvisuals.client.module;

import ru.he3hauka.toolvisuals.client.module.VisualSetting.Kind;

record SettingSpec(VisualModule module, Kind kind, double min, double max, double step, double initial, String[] choices) {
    SettingSpec(VisualModule module, double min, double max, double step, double initial) {
        this(module, Kind.NUMBER, min, max, step, initial, new String[0]);
    }

    SettingSpec(VisualModule module, boolean initial) {
        this(module, Kind.BOOLEAN, 0, 1, 1, initial ? 1 : 0, new String[0]);
    }

    SettingSpec(VisualModule module, int initial, String... choices) {
        this(module, Kind.CHOICE, 0, choices.length - 1, 1, initial, choices);
    }

    static SettingSpec require(String key) {
        var spec = HudSettings.find(key);
        if (spec == null) spec = PlayerSettings.find(key);
        if (spec == null) spec = WorldSettings.find(key);
        if (spec == null) spec = RenderSettings.find(key);
        if (spec == null) spec = PerformanceSettings.find(key);
        if (spec == null) throw new IllegalStateException(key);
        return spec;
    }
}
