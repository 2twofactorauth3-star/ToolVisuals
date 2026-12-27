package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.Frame;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;
import ru.he3hauka.toolvisuals.client.effects.StrikeWreckage.Fragment;

import static ru.he3hauka.toolvisuals.client.effects.FxMesh.*;

final class StrikeFragments {
    static void draw(VertexSink sink, Frame frame, Vec3 center, double age, StrikeWreckage site) {
        double partial = Math.clamp(age - site.tick(), 0, 1);
        for (var part : site.parts()) {
            double alpha = Math.clamp((100 - age) / 16, 0, 1);
            Vec3 p = center.add(part.previous().lerp(part.position(), partial));
            double spin = part.roll() - (1 - partial) * part.spin();
            double yaw = part.id() * 2.4 + spin * .59;
            double size = switch (part.id()) {
                case 0, 1 -> .56;
                case 2, 3, 4 -> .34;
                case 5, 6, 7 -> .235;
                default -> .073 + (part.id() % 5) * .023;
            };
            Vec3 axis = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
            Vec3 tilt = new Vec3(-axis.z * Math.cos(spin), Math.sin(spin), axis.x * Math.cos(spin));
            Vec3 normal = axis.cross(tilt);
            double width = part.id() == 3 ? .11 : .32 + .09 * (part.id() % 4);
            Vec3 offset = p.add(0, .013 + size * (.06 + width * Math.abs(tilt.y)), 0);
            sheet(sink, part, offset, axis.scale(size), tilt.scale(width * size), normal.scale(size * .055), alpha);
            if (part.hits() == 0 && age < 31) {
                if (part.id() < 7) {
                    for (int j = 1; j <= 4; j++) {
                        Vec3 smoke = p.subtract(part.velocity().scale(j * 1.19));
                        StrikePlume.puff(sink, frame, smoke, .13 + .051 * j, .12 + .064 * j, j,
                                fade(0x363333, (1 - age / 31) * (.93 - .14 * j)), 0x68594d);
                    }
                }
                Vec3 end = p.subtract(part.velocity().scale(1.75));
                double heat = 1 - age / 31;
                line(sink, p, end, frame.right().scale(.019), fade(0xff8430, heat));
                spark(sink, frame, p, .052, fade(0xffd285, heat));
            }
        }
    }

    private static void sheet(VertexSink sink, Fragment part, Vec3 p, Vec3 x, Vec3 z, Vec3 n, double alpha) {
        var a = p.subtract(x).subtract(z);
        var b = p.add(x).subtract(z.scale(.68));
        boolean wing = part.id() < 2;
        double taper = wing ? 1 : .24 + .18 * (part.id() % 5);
        var c = p.add(x.scale(taper)).add(z.scale(wing ? .19 : .68));
        var d = p.subtract(x.scale(wing ? .89 : .15 + .22 * (part.id() % 4))).add(z);
        int outside = wing ? 0xaaa998 : part.id() % 3 == 0 ? 0x363736 : 0x75756d;
        face(sink, a.add(n), b.add(n), c.add(n), d.add(n), fade(outside, alpha));
        face(sink, a.subtract(n), b.subtract(n), c.subtract(n), d.subtract(n), fade(wing ? 0x8c8e80 : 0x47483f, alpha));
        edge(sink, a, b, n, fade(0x252626, alpha));
        edge(sink, b, c, n, fade(0x57534a, alpha));
        edge(sink, c, d, n, fade(0x32322f, alpha));
        edge(sink, d, a, n, fade(0x292a28, alpha));
        if (wing) {
            Vec3 lip = n.scale(1.08);
            line(sink, a.lerp(d, .26).add(lip), b.lerp(c, .26).add(lip), z.scale(.07), fade(0x333632, alpha));
            line(sink, a.lerp(d, .26).subtract(lip), b.lerp(c, .26).subtract(lip), z.scale(.07), fade(0x282926, alpha));
            var bent = n.scale(n.y > 0 ? 6.9 : -6.9);
            face(sink, b, c, c.add(bent.scale(.52)), b.add(bent), fade(0x65655b, alpha));
            line(sink, b.add(bent), c.add(bent.scale(.52)), bent.scale(.09), fade(0x252825, alpha));
        }
    }

    private static void edge(VertexSink sink, Vec3 a, Vec3 b, Vec3 n, int color) {
        face(sink, a.add(n), b.add(n), b.subtract(n), a.subtract(n), color);
    }
}
