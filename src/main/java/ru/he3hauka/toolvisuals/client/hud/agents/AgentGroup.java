package ru.he3hauka.toolvisuals.client.hud.agents;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import ru.he3hauka.toolvisuals.client.hud.layout.HudElement;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPlacement.Bounds;

final class AgentGroup {
    static final int LIMIT = 4;
    private final AgentRoute[] routes = new AgentRoute[LIMIT];
    private final EnumMap<HudElement, Bounds>[] lanes;
    private final EnumMap<HudElement, int[]> owners = new EnumMap<>(HudElement.class);
    private final int[] assigned = new int[LIMIT];
    private int members;

    @SuppressWarnings("unchecked")
    AgentGroup() {
        lanes = new EnumMap[LIMIT];
        for (int i = 0; i < LIMIT; i++) {
            routes[i] = new AgentRoute();
            lanes[i] = new EnumMap<>(HudElement.class);
        }
    }

    void reset() {
        for (AgentRoute route : routes) route.reset();
        owners.clear();
        for (var lane : lanes) lane.clear();
    }

    void win(double now) {
        for (AgentRoute route : routes) route.celebrate(now);
    }

    AgentRoute route(int index) {
        return routes[index];
    }

    Map<HudElement, Bounds> lane(int index) {
        return lanes[index];
    }

    void distribute(Map<HudElement, Bounds> panels, float scale, int count) {
        for (var lane : lanes) lane.clear();
        for (int i = count; i < LIMIT; i++) routes[i].reset();
        if (count != members) {
            members = count;
            owners.clear();
        }
        if (count == 1) {
            lanes[0].putAll(panels);
            return;
        }
        if (panels.isEmpty()) return;
        owners.keySet().retainAll(panels.keySet());
        Arrays.fill(assigned, 0);
        for (var entry : owners.entrySet()) {
            int[] slots = entry.getValue();
            float available = panels.get(entry.getKey()).width / scale;
            for (int i = 0; i < count; i++) {
                if (available < (i + 1) * 14) slots[i] = -1;
                if (slots[i] >= 0) assigned[slots[i]]++;
            }
        }
        for (var entry : panels.entrySet()) {
            Bounds b = entry.getValue();
            int[] slots = owners.get(entry.getKey());
            boolean fresh = slots == null;
            if (fresh) {
                slots = new int[LIMIT];
                Arrays.fill(slots, -1);
                owners.put(entry.getKey(), slots);
            }
            int seats = 0;
            while (seats < count) {
                if (slots[seats] == -1) {
                    int padding = fresh || seats == 0 ? 0 : 2;
                    if (b.width < ((seats + 1) * 14 + padding) * scale) break;
                    int chosen = choose(slots, count);
                    slots[seats] = chosen;
                    assigned[chosen]++;
                }
                seats++;
            }
        }
        for (int agent = 0; agent < count; agent++) {
            if (assigned[agent] == 0) transferSpareLane(agent);
        }
        for (var entry : panels.entrySet()) {
            Bounds b = entry.getValue();
            int[] slots = owners.get(entry.getKey());
            int seats = 0;
            while (seats < count && slots[seats] >= 0) seats++;
            if (seats == 0) continue;
            float width = b.width / seats;
            for (int i = 0; i < seats; i++) {
                lanes[slots[i]].put(entry.getKey(), new Bounds(b.x + i * width, b.y, width, b.height));
            }
        }
    }

    private void transferSpareLane(int agent) {
        for (var entry : owners.entrySet()) {
            var slots = entry.getValue();
            for (int index = 0; index < members; index++) {
                int donor = slots[index];
                if (donor < 0 || assigned[donor] < 2) continue;
                if (routes[donor].support() == entry.getKey()) continue;
                slots[index] = agent;
                assigned[donor]--;
                assigned[agent]++;
                return;
            }
        }
    }

    private int choose(int[] slots, int count) {
        int best = -1;
        for (int i = 0; i < count; i++) {
            boolean taken = false;
            for (int slot : slots) if (slot == i) taken = true;
            if (!taken && (best < 0 || assigned[i] < assigned[best])) best = i;
        }
        return best;
    }
}
