package ru.he3hauka.toolvisuals.client.hud.agents;

import ru.he3hauka.toolvisuals.client.hud.layout.HudPlacement.Bounds;

final class AgentWalk {
    private double x;
    private double time;
    private float direction;
    private Bounds previous;
    private float scale;
    private double left, right, leftSince, rightSince;

    void reset() {
        previous = null;
    }

    private void limits(Bounds lane, float size, double now, double dt) {
        double min = lane.x + 7 * size;
        double max = Math.max(min, lane.x + lane.width - 7 * size);
        double shift = lane.x - previous.x;
        boolean translated = Math.abs(shift) > AgentGroup.LIMIT * Math.abs(previous.width - lane.width) + .01;
        if (translated || size != scale) {
            x = lane.x + (x - previous.x) * size / scale;
            left = min;
            right = max;
            leftSince = rightSince = now;
            return;
        }
        double expansion = dt * size * 9;
        if (min >= left) {
            left = min;
            leftSince = now;
        } else if (now - leftSince >= 1.0) left = Math.max(min, left - expansion);
        if (max <= right) {
            right = max;
            rightSince = now;
        } else if (now - rightSince >= 1.0) right = Math.min(max, right + expansion);
        if (left > right) {
            left = min;
            right = max;
        }
    }

    AgentRoute.Point step(Bounds lane, float size, double now, int member) {
        double dt = 0;
        if (previous == null || now < time) {
            left = lane.x + 7 * size;
            right = Math.max(left, lane.x + lane.width - 7 * size);
            leftSince = rightSince = now;
            x = left + Math.min((right - left) * .5, member * 9 * size);
            direction = 1;
        } else {
            dt = now - time;
            limits(lane, size, now, dt);
        }
        previous = lane;
        scale = size;
        time = now;
        double span = right - left;
        if (span < size) {
            x = left + span * .5;
        } else {
            double offset = Math.clamp(x - left, 0, span);
            double distance = (direction > 0 ? offset : 2 * span - offset) + dt * Math.min(17 * size, span * 2);
            double phase = distance % (2 * span);
            x = left + Math.min(phase, 2 * span - phase);
            direction = phase < span ? 1 : -1;
        }
        return new AgentRoute.Point((float) x, lane.y, direction);
    }
}
