package ru.he3hauka.toolvisuals.client.hud.layout;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPlacement.Bounds;

/** One-shot placement in GUI pixels. Never shrink widgets or partially apply a failed layout. */
final class HudArrange {
    private HudArrange() {}

    static boolean conflicts(Bounds a, Bounds b, float gap) {
        return a.x < b.x + b.width + gap && b.x < a.x + a.width + gap
                && a.y < b.y + b.height + gap && b.y < a.y + a.height + gap;
    }

    static Map<HudElement, HudPosition> spread(Map<HudElement, Bounds> boxes, Bounds toolbar,
                                                int width, int height, float gap) {
        return spread(boxes, toolbar, width, height, gap, java.util.Set.of());
    }

    static Map<HudElement, HudPosition> spread(Map<HudElement, Bounds> boxes, Bounds toolbar,
                                                int width, int height, float gap, java.util.Set<HudElement> locked) {
        var order = new ArrayList<>(boxes.keySet());
        order.removeAll(locked);
        order.sort(Comparator.<HudElement>comparingDouble(e -> -boxes.get(e).width * boxes.get(e).height)
                .thenComparingInt(Enum::ordinal));
        var occupied = new ArrayList<Bounds>();
        occupied.add(toolbar);
        for (var key : locked) if (boxes.containsKey(key)) occupied.add(boxes.get(key));
        var changes = new EnumMap<HudElement, HudPosition>(HudElement.class);
        for (var element : order) {
            var original = boxes.get(element);
            var slot = nearest(original, occupied, width, height, gap);
            if (slot == null) return null;
            occupied.add(slot);
            if (Math.abs(slot.x - original.x) > .001f || Math.abs(slot.y - original.y) > .001f)
                changes.put(element, HudPosition.fromPixels(slot.x, slot.y, width, height, slot.width, slot.height));
        }
        return changes;
    }

    // Test the original position, screen edges and the free edges of already placed panels.
    private static Bounds nearest(Bounds b, List<Bounds> occupied, int w, int h, float gap) {
        float maxX = w - b.width, maxY = h - b.height;
        if (maxX < -.001f || maxY < -.001f) return null;
        float[] xs = new float[3 + occupied.size() * 2], ys = new float[xs.length];
        xs[0] = b.x; ys[0] = b.y;
        xs[2] = maxX; ys[2] = maxY;
        int i = 3;
        for (var other : occupied) {
            xs[i] = other.x - gap - b.width;
            ys[i++] = other.y - gap - b.height;
            xs[i] = other.x + other.width + gap;
            ys[i++] = other.y + other.height + gap;
        }
        Bounds best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (float x : xs) {
            if (x < 0 || x > maxX + .001f) continue;
            candidates: for (float y : ys) {
                if (y < 0 || y > maxY + .001f) continue;
                double score = (x-b.x)*(x-b.x) + (y-b.y)*(y-b.y);
                if (score >= distance) continue;
                var candidate = new Bounds(x, y, b.width, b.height);
                for (var other : occupied)
                    if (conflicts(candidate, other, gap - .001f)) continue candidates;
                if (score == 0) return candidate;
                best = candidate;
                distance = score;
            }
        }
        return best;
    }
}
