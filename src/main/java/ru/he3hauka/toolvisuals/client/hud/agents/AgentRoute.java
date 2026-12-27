package ru.he3hauka.toolvisuals.client.hud.agents;

import java.util.Map;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.hud.layout.HudElement;
import ru.he3hauka.toolvisuals.client.hud.layout.HudPlacement.Bounds;

final class AgentRoute {
    record Point(float x, float y, float direction) {}
    record Motion(double time, double seconds, boolean asleep, boolean cheering, double lift) {}
    private final AgentWalk walk = new AgentWalk();
    private Object owner;
    private double last, active, clock, victory, departure, duration;
    private Vec3 previous;
    private float yaw, pitch;
    private HudElement current, destination;
    private Point lastPoint, launch;
    private float launchWidth, launchHeight;
    private double hiddenAt = Double.NaN;

    HudElement support() {
        return destination == null ? current : null;
    }

    private void hide() {
        hiddenAt = Double.NaN;
        current = destination = null;
        lastPoint = launch = null;
        walk.reset();
    }

    void reset() {
        owner = null;
        previous = null;
        hide();
        clock = 0;
        victory = Double.NEGATIVE_INFINITY;
    }

    void celebrate(double now) {
        active = victory = now;
    }

    Motion advance(Object player, double now, double speed, Vec3 point, float turn, float tilt,
                   boolean action, boolean sleep, boolean cheer) {
        if (owner != player || now < last) {
            reset();
            owner = player;
            last = active = now;
        }
        if (action || yaw != turn || pitch != tilt || previous == null || previous.distanceToSqr(point) > .00001)
            active = now;
        yaw = turn;
        pitch = tilt;
        previous = point;
        boolean dancing = cheer && now >= victory && now - victory < 2;
        boolean resting = sleep && now - active >= 18 && destination == null && !dancing;
        if (!resting && (!dancing || destination != null) && now - last < .5) clock += Math.min(.12, now - last) * speed;
        last = now;
        double lift = dancing ? 4 * Math.abs(Math.sin((now - victory) * Math.PI * 3)) : 0;
        return new Motion(clock, now, resting, dancing, lift);
    }

    private static HudElement initial(Map<HudElement, Bounds> panels, int member) {
        var ids = panels.keySet().iterator();
        for (int n = member % panels.size(); n > 0; n--) ids.next();
        return ids.next();
    }

    private HudElement next(Map<HudElement, Bounds> panels) {
        boolean found = false;
        for (var id : panels.keySet()) {
            if (found) return id;
            found = id == current;
        }
        return panels.keySet().iterator().next();
    }

    private void depart(HudElement target, Point origin, double time, int width, int height, double length) {
        destination = target;
        departure = time;
        duration = length;
        launch = origin;
        launchWidth = width;
        launchHeight = height;
        walk.reset();
    }

    Point location(Map<HudElement, Bounds> panels, float size, int width, int height,
                   Motion motion, int member, boolean roam) {
        if (panels.isEmpty()) {
            if (Double.isNaN(hiddenAt)) hiddenAt = motion.seconds;
            if (motion.seconds - hiddenAt > .3) hide();
            return null;
        }
        if (!Double.isNaN(hiddenAt)) {
            if (motion.seconds - hiddenAt > .3) hide();
            hiddenAt = Double.NaN;
        }
        double t = motion.time;
        double delay = 6 + member * .42;
        if (current == null) {
            current = initial(panels, member);
            departure = t + delay;
        }
        if (destination != null && !roam) {
            current = panels.containsKey(current) ? current : initial(panels, member);
            destination = null;
            walk.reset();
        }
        if (destination != null && !panels.containsKey(destination)) {
            var fallback = panels.containsKey(current) ? current : initial(panels, member);
            depart(fallback, lastPoint, t, width, height, .38);
        } else if (destination == null && !panels.containsKey(current)) {
            var fallback = initial(panels, member);
            if (roam && lastPoint != null && !motion.asleep) {
                depart(fallback, lastPoint, t, width, height, .48);
            } else {
                current = fallback;
                departure = t + delay;
                walk.reset();
            }
        }
        if (destination == null) {
            lastPoint = walk.step(panels.get(current), size, t, member);
            if (!roam || panels.size() < 2 || motion.asleep) departure = t + delay;
            if (!roam || motion.asleep || motion.cheering || t < departure) return lastPoint;
            depart(next(panels), lastPoint, t, width, height, .84);
        }
        Point to = walk.step(panels.get(destination), size, t, member);
        double f = Math.clamp((t - departure) / duration, 0, 1);
        if (f >= 1) {
            current = destination;
            destination = null;
            departure = t + delay;
            return lastPoint = to;
        }
        float x = Math.clamp(launch.x * width / launchWidth, 7 * size, width - 7 * size);
        float y = Math.clamp(launch.y * height / launchHeight, 0, height - 16 * size);
        double blend = f * f * (3 - 2 * f);
        double lift = Math.min((24 + member * 4) * size, Math.min(y, to.y)) * 4 * f * (1 - f);
        return lastPoint = new Point((float)(x + blend * (to.x - x)),
                (float)(y + blend * (to.y - y) - lift), to.x >= x ? 1 : -1);
    }
}
