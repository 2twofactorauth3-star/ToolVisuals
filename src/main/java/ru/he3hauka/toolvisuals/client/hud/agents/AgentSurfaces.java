package ru.he3hauka.toolvisuals.client.hud.agents;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import ru.he3hauka.toolvisuals.client.hud.layout.HudElement;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPlacement.Bounds;

final class AgentSurfaces {
    private static final float EPSILON = .01f;
    private final ArrayList<Panel> panels = new ArrayList<>();
    private final EnumMap<HudElement, Edges> elements = new EnumMap<>(HudElement.class);
    private final EnumMap<HudElement, Bounds> tracks = new EnumMap<>(HudElement.class);
    private final EnumMap<HudElement, Boolean> lower = new EnumMap<>(HudElement.class);

    private record Panel(float x, float y, float right, float bottom, float corner) {}

    private static final class Edges {
        Panel top;
        Panel bottom;

        void include(Panel row) {
            if (top == null || row.y < top.y - EPSILON || Math.abs(row.y - top.y) <= EPSILON
                    && row.right - row.x > top.right - top.x + EPSILON) top = row;
            if (bottom == null || row.bottom > bottom.bottom + EPSILON || Math.abs(row.bottom - bottom.bottom) <= EPSILON
                    && row.right - row.x > bottom.right - bottom.x + EPSILON) bottom = row;
        }
    }

    boolean below(HudElement id) {
        return id != null && lower.getOrDefault(id, false);
    }

    void begin() {
        panels.clear();
        elements.clear();
        tracks.clear();
    }

    void reset() {
        begin();
        lower.clear();
    }

    void add(HudElement element, float x, float y, float width, float height, float corner, boolean selected) {
        if (element == null || !Float.isFinite(x + y + width + height + corner) || width <= 0 || height < 1) return;
        var panel = new Panel(x, y, x + width, y + height, corner);
        panels.add(panel);
        if (selected) elements.computeIfAbsent(element, key -> new Edges()).include(panel);
    }

    Map<HudElement, Bounds> resolve(float size, int width, int height) {
        tracks.clear();
        if (size <= 0 || !Float.isFinite(size) || width <= 0 || height < size * 16) return tracks;
        lower.keySet().retainAll(elements.keySet());
        for (var entry : elements.entrySet()) {
            var id = entry.getKey();
            var edges = entry.getValue();
            boolean below = lower.getOrDefault(id, false) && edges.top.y < 18 * size;
            var track = space(below ? edges.bottom : edges.top, below, size, width, height);
            if (track == null) {
                below = !below;
                track = space(below ? edges.bottom : edges.top, below, size, width, height);
            }
            if (track != null) {
                lower.put(id, below);
                tracks.put(id, track);
            }
        }
        return tracks;
    }

    private boolean occupied(float x, float y, float width, float height) {
        for (Bounds track : tracks.values()) {
            if (x + width > track.x + EPSILON && x < track.x + track.width - EPSILON
                    && y + height > track.y + EPSILON && y < track.y + track.height - EPSILON) return true;
        }
        return false;
    }

    private Bounds space(Panel panel, boolean below, float size, int width, int height) {
        if (panel.x < -EPSILON || panel.right > width + EPSILON
                || panel.y < -EPSILON || panel.bottom > height + EPSILON) return null;
        float tall = 16 * size;
        float y = below ? panel.bottom : panel.y - tall;
        if (y < -EPSILON || y + tall > height + EPSILON) return null;
        y = Math.clamp(y, 0, height - tall);
        float inset = Math.max(0, panel.corner - 6 * size);
        float left = Math.max(0, panel.x + inset);
        float right = Math.min(width, panel.right - inset);
        float best = left;
        float length = 0;
        while (left < right) {
            float end = right;
            float resume = right;
            for (var obstacle : panels) {
                if (obstacle == panel || obstacle.bottom <= y + EPSILON || obstacle.y >= y + tall - EPSILON
                        || obstacle.right <= left || obstacle.x >= end) continue;
                end = Math.max(obstacle.x, left);
                resume = obstacle.right;
            }
            if (end - left > length) {
                best = left;
                length = end - left;
            }
            left = resume;
        }
        if (length < size * 14 || occupied(best, y, length, tall)) return null;
        return new Bounds(best, y, length, tall);
    }
}
