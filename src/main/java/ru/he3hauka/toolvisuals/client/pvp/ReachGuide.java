package ru.he3hauka.toolvisuals.client.pvp;

import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.optimization.geometry.LineMesh;
import ru.he3hauka.toolvisuals.client.optimization.geometry.UnitCircle;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;

public final class ReachGuide {
    static final int ARC = 0, RING = 1, BOTH = 2, OFF = 3;
    static final int IN_RANGE = 0x79e5a0, OUTSIDE = 0xff7581, IDLE = 0xbda5ff;
    private static final double[] SAMPLES = {.59, .76, .43, .26};
    static Player target;

    static int mode() {
        return (int) ToolVisualsClient.CONFIG.value(VisualSetting.SMART_AIM_RANGE);
    }

    static double distance(double attribute) {
        return Double.isFinite(attribute) ? Math.clamp(attribute, 0, 6) : 0;
    }

    static boolean visible(AABB box, Vec3 eye, double range, Predicate<Vec3> clear) {
        if (range <= 0 || !Double.isFinite(range)) return false;
        Vec3 closest = new Vec3(Math.clamp(eye.x, box.minX, box.maxX),
                Math.clamp(eye.y, box.minY, box.maxY), Math.clamp(eye.z, box.minZ, box.maxZ));
        if (eye.distanceToSqr(closest) > range * range) return false;
        if (clear.test(closest)) return true;
        for (double height : SAMPLES) {
            Vec3 point = SmartAim.surface(box, eye, height);
            if (point != null && point.distanceToSqr(eye) <= range * range && clear.test(point)) return true;
        }
        return false;
    }

    public static void extract(Minecraft client, LineMesh strokes, float partial) {
        if (!SmartAim.available(client) || client.gui.hud.isHidden() || NoRender.hides(RenderOption.ALL_HUD)) return;
        int mode = mode();
        if (mode == OFF) return;
        var player = client.player;
        double reach = distance(player.entityInteractionRange());
        if (reach <= 0) return;
        Vec3 self = player.getPosition(partial);
        int color = IDLE;
        Player rival = target;
        if (rival != null && SmartAim.visiblePlayer(client, rival)) {
            var position = rival.getPosition(partial);
            var box = rival.getBoundingBox().move(position.subtract(rival.position()));
            Vec3 eye = player.getEyePosition(partial);
            Predicate<Vec3> clear = point -> SmartAim.clear(client, rival, eye, point);
            if (visible(box, eye, reach, clear)) color = IN_RANGE;
            else if (visible(box, eye, reach + 2, clear)) color = OUTSIDE;
            if (color != IDLE && mode != RING)
                arc(strokes, self, position, rival.getBbWidth() * .75 + .08, color);
        }
        if (mode == RING || mode == BOTH) ring(strokes, self, reach, color);
    }

    static void ring(LineMesh lines, Vec3 center, double radius, int color) {
        double y = center.y + .035;
        double x = center.x + radius;
        double z = center.z;
        for (int i = 1; i <= 64; i++) {
            double nextX = center.x + UnitCircle.x(i, 64) * radius;
            double nextZ = center.z + UnitCircle.z(i, 64) * radius;
            stroke(lines, x, y, z, nextX, nextZ, color, 170);
            x = nextX;
            z = nextZ;
        }
    }

    static void arc(LineMesh lines, Vec3 self, Vec3 rival, double radius, int color) {
        double facing = Math.atan2(self.z - rival.z, self.x - rival.x);
        double y = rival.y + .055;
        double x = 0;
        double z = 0;
        for (int i = 0; i <= 32; i++) {
            double t = i / 32d;
            double angle = facing + (t - .5) * Math.PI * .92;
            double nextX = rival.x + radius * Math.cos(angle);
            double nextZ = rival.z + radius * Math.sin(angle);
            int alpha = 45 + (int) (210 * Math.sin(Math.PI * (i - .5) / 32));
            if (i > 0) stroke(lines, x, y, z, nextX, nextZ, color, alpha);
            x = nextX;
            z = nextZ;
        }
    }

    private static void stroke(LineMesh lines, double x, double y, double z, double nx, double nz, int color, int alpha) {
        lines.line(x, y, z, nx, y, nz, (alpha / 5 << 24) | color, 5);
        lines.line(x, y, z, nx, y, nz, (alpha << 24) | color, 1.8f);
    }
}
