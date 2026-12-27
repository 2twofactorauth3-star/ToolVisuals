package ru.he3hauka.toolvisuals.client.module;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;

final class WorldSettings {
    static SettingSpec find(String key) {
        return switch (key) {
            case "AMBIENCE_SEASON" -> new SettingSpec(AMBIENCE, 0, "Winter", "Summer", "Spring", "Autumn");
            case "AMBIENCE_STRENGTH" -> new SettingSpec(AMBIENCE, 0, 1, .05, .7);
            case "AMBIENCE_PARTICLES" -> new SettingSpec(AMBIENCE, true);
            case "AMBIENCE_DENSITY" -> new SettingSpec(AMBIENCE, 0, 1, .05, .65);
            case "TIME" -> new SettingSpec(WORLD_CUSTOMIZER, 0, "Server", "Day", "Sunset", "Night");
            case "CLEAR_WEATHER" -> new SettingSpec(WORLD_CUSTOMIZER, true);
            case "SKY_TINT" -> new SettingSpec(WORLD_CUSTOMIZER, 0, "Natural", "Lavender", "Rose", "Azure", "Amber");
            case "FOG_DISTANCE" -> new SettingSpec(WORLD_CUSTOMIZER, 0, 256, 16, 0);
            case "BRIGHTNESS" -> new SettingSpec(FULL_BRIGHT, 0, 1, .05, 1);
            case "AMBIENT_KIND" -> new SettingSpec(WORLD_PARTICLES, 0, "Glow", "Petals", "Snowflake", "Spark");
            case "AMBIENT_COLOR" -> new SettingSpec(WORLD_PARTICLES, 0,"Lavender","Rose","Azure","Mint","Amber","White");
            case "AMBIENT_DENSITY" -> new SettingSpec(WORLD_PARTICLES, 1, 8, 1, 3);
            case "AMBIENT_RADIUS" -> new SettingSpec(WORLD_PARTICLES, 3, 16, 1, 8);
            case "WAYPOINT_DEATH" -> new SettingSpec(WAYPOINTS, true);
            case "WAYPOINT_DISTANCE" -> new SettingSpec(WAYPOINTS, true);
            case "WAYPOINT_BEAM" -> new SettingSpec(WAYPOINTS, true);
            case "WAYPOINT_RANGE" -> new SettingSpec(WAYPOINTS, 64, 8192, 64, 2048);
            case "WAYPOINT_SCALE" -> new SettingSpec(WAYPOINTS, .7, 1.5, .1, 1);
            case "PRESENTS_HUD" -> new SettingSpec(TOOL_PRESENTS, true);
            case "PRESENTS_MARKERS" -> new SettingSpec(TOOL_PRESENTS, true);
            case "PRESENTS_ROUTE" -> new SettingSpec(TOOL_PRESENTS, true);
            case "PRESENTS_X" -> new SettingSpec(TOOL_PRESENTS, 0, 100, 1, 50);
            case "PRESENTS_Y" -> new SettingSpec(TOOL_PRESENTS, 0, 100, 1, 86);
            case "PRESENTS_SCALE" -> new SettingSpec(TOOL_PRESENTS, .7, 2, .1, 1.2);
            case "CLIP_RESOLUTION" -> new SettingSpec(REPLAY, 2, "480p", "720p", "1080p", "1440p", "2160p");
            case "CLIP_FPS" -> new SettingSpec(REPLAY, 30, 60, 1, 60);
            case "REPLAY_CHAT" -> new SettingSpec(REPLAY, false);
            case "REPLAY_FILE_LIMIT" -> new SettingSpec(REPLAY, 128, 2048, 128, 1024);
            case "PRESENTS_WHEEL_RESIZE" -> new SettingSpec(TOOL_PRESENTS, true);
            case "PRESENTS_SERVER" -> new SettingSpec(TOOL_PRESENTS, 0, "Presents unselected", "Presents grief 1", "Presents grief 2");
            case "RAIN_DENSITY" -> new SettingSpec(BETTER_RAIN, 1, 16, 1, 7);
            case "RAIN_SPLASH" -> new SettingSpec(BETTER_RAIN, true);
            case "RAIN_RIPPLES" -> new SettingSpec(BETTER_RAIN, true);
            default -> null;
        };
    }
}
