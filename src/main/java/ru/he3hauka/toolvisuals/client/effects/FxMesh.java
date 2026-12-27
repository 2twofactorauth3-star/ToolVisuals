package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.Frame;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;

final class FxMesh {
    static int fade(int rgb, double alpha) {
        return (int)(255 * Math.clamp(alpha, 0, 1)) << 24 | rgb & 0xffffff;
    }

    static void face(VertexSink sink, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        sink.vertex((float)a.x, (float)a.y, (float)a.z, color);
        sink.vertex((float)b.x, (float)b.y, (float)b.z, color);
        sink.vertex((float)c.x, (float)c.y, (float)c.z, color);
        sink.vertex((float)d.x, (float)d.y, (float)d.z, color);
    }

    static void line(VertexSink sink, Vec3 start, Vec3 end, Vec3 side, int color) {
        face(sink, start.subtract(side), end.subtract(side), end.add(side), start.add(side), color);
    }

    static void spark(VertexSink sink, Frame frame, Vec3 p, double size, int color) {
        var up = frame.up().scale(size);
        line(sink, p.subtract(up), p.add(up), frame.right().scale(size), color);
    }

    static void ring(VertexSink sink, Vec3 p, double radius, double width, int color, int sides) {
        Vec3 outer = p.add(radius, 0, 0);
        Vec3 inner = p.add(radius - width, 0, 0);
        for (int i = 1; i <= sides; i++) {
            double angle = Math.TAU * i / sides;
            var unit = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            var a = p.add(unit.scale(radius));
            var b = p.add(unit.scale(radius - width));
            face(sink, outer, inner, b, a, color);
            outer = a;
            inner = b;
        }
    }
}
