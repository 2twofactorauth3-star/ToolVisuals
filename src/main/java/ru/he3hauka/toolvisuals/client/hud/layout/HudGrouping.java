package ru.he3hauka.toolvisuals.client.hud.layout;

import java.util.List;
import ru.he3hauka.toolvisuals.client.config.ClientConfig;
import ru.he3hauka.toolvisuals.client.hud.info.InfoHudPart;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import static ru.he3hauka.toolvisuals.client.hud.layout.HudElement.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

/** Resolve the clicked item's action without moving the rest of its group. */
record HudGrouping(VisualSetting setting, int value, boolean join, String label) {
    private static final List<HudElement> ARMOR_ROWS = List.of(ARMOR, ARMOR_2, ARMOR_3, ARMOR_4);
    private static final List<VisualSetting> SLOTS = List.of(ARMOR_HELMET_GROUP, ARMOR_CHEST_GROUP,
            ARMOR_LEGS_GROUP, ARMOR_BOOTS_GROUP);

    static HudGrouping resolve(ClientConfig config, HudElement element, VisualSetting clicked) {
        if (config.hudLocked(element)) return null;
        var part = InfoHudPart.forElement(element);
        if (part != null && config.flag(part.separate) && !config.hudLocked(INFO))
            return new HudGrouping(part.separate, 0, true, "join");
        if (element == INFO) {
            for (var item : InfoHudPart.ALL)
                if (item.separate == clicked && item.enabled(config) && !config.flag(clicked)
                        && !config.hudLocked(item.element))
                    return new HudGrouping(clicked, 1, false, "setting." + clicked.id);
            return null;
        }
        int group = ARMOR_ROWS.indexOf(element);
        if (group < 0 || clicked == null || !SLOTS.contains(clicked) || config.value(clicked) != group) return null;
        int[] counts = new int[4];
        for (var slot : SLOTS) counts[(int)config.value(slot)]++;
        boolean join = counts[group] == 1;
        for (int i = 0; i < counts.length; i++) {
            if (i == group || config.hudLocked(ARMOR_ROWS.get(i))) continue;
            if ((counts[i] > 0) == join)
                return new HudGrouping(clicked, i, join, join ? "join" : "detach_" + SLOTS.indexOf(clicked));
        }
        return null;
    }
}
