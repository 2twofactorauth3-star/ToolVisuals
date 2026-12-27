package ru.he3hauka.toolvisuals.client.effects;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

final class StrikeMesh {
    record Corner(Vec3 point, Vec3 normal, int color) {}
    static final Vec3 X = new Vec3(1, 0, 0);
    static final Vec3 Y = new Vec3(0, 1, 0);
    static final Vec3 Z = new Vec3(0, 0, 1);
    private final List<Corner> vertices = new ArrayList<>();
    final boolean fine;

    StrikeMesh(boolean fine) {
        this.fine = fine;
    }

    Corner[] bake() {
        return vertices.toArray(Corner[]::new);
    }

    void vertex(Vec3 point, Vec3 normal, int color) {
        vertices.add(new Corner(point, normal, color));
    }

    void panel(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 outward, int rgb) {
        Vec3 n = c.subtract(a).cross(d.subtract(b)).normalize();
        if (n.dot(outward) < 0) n = n.scale(-1);
        vertex(a, n, rgb);
        vertex(b, n, rgb);
        vertex(c, n, rgb);
        vertex(d, n, rgb);
    }

    void box(Vec3 center, double length, double height, double width, int color) {
        Vec3 x = X.scale(length * .5);
        Vec3 y = Y.scale(height * .5);
        Vec3 z = Z.scale(width * .5);
        for (int sign = -1; sign <= 1; sign += 2) {
            plane(center, x.scale(sign), y, z, color);
            plane(center, y.scale(sign), z, x, color);
            plane(center, z.scale(sign), x, y, color);
        }
    }

    private void plane(Vec3 center, Vec3 normal, Vec3 u, Vec3 v, int color) {
        var p = center.add(normal);
        panel(p.subtract(u).subtract(v), p.add(u).subtract(v), p.add(u).add(v), p.subtract(u).add(v), normal, color);
    }

    void tube(Vec3 start, Vec3 end, double r, double tip, int color, int cap, int segments) {
        Vec3 axis = end.subtract(start).normalize();
        Vec3 u = axis.cross(Math.abs(axis.y) > .9 ? Z : Y).normalize();
        Vec3 v = axis.cross(u);
        Vec3 a = u;
        for (int i = 1; i <= segments; i++) {
            double theta = Math.TAU * i / segments;
            Vec3 b = u.scale(Math.cos(theta)).add(v.scale(Math.sin(theta)));
            Vec3 c = end.add(a.scale(tip));
            Vec3 d = end.add(b.scale(tip));
            panel(start.add(a.scale(r)), start.add(b.scale(r)), d, c, a.add(b), color);
            if (cap >= 0) panel(end, c, d, end, axis, cap);
            a = b;
        }
    }
}
