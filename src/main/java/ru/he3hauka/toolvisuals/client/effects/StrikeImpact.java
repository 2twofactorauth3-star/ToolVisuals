package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.Frame;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;

import static ru.he3hauka.toolvisuals.client.effects.FxMesh.*;

final class StrikeImpact {
    static void draw(VertexSink sink, Frame f, Vec3 center, double age, StrikeWreckage site) {
        boolean crowded = ru.he3hauka.toolvisuals.client.optimization.MassPvp.active();
        if (site != null) {
            site.ash().draw(sink, center, age, crowded);
            StrikeFragments.draw(sink, f, center, age, site);
        }
        if (site != null && age > 22) {
            var surface = site.ash().patches();
            int count = crowded ? 4 : 11;
            for (int i = 0; i < count && !surface.isEmpty(); i++) {
                var patch = surface.get((i * 181 + 19) % surface.size());
                double progress = (age - 22 - i * 2) / 57;
                if (progress <= 0 || progress >= 1) continue;
                Vec3 puff = center.add(patch.x() + progress * .87, patch.y() + progress * (1.1 + i % 4 * .42),
                        patch.z() + Math.sin(progress * 4 + i) * .19);
                double opacity = Math.sin(Math.PI * progress) * patch.density();
                StrikePlume.puff(sink, f, puff, .35 + progress * .6, .43 + progress, i, fade(0x3e3933, .48 * opacity), 0x675e55);
                StrikePlume.puff(sink, f, puff.add(.06, .09, 0), .3, .45, i + 2, fade(0x56514b, .27 * opacity), 0x847567);
            }
        }
        if (age >= 74) return;
        StrikePlume.pressure(sink, f, center, age, crowded);
        StrikePlume.bloom(sink, f, center, age, crowded);
        for (int i = 0; i < (crowded ? 39 : 108); i++) ember(sink, f, center, i, age);
    }

    private static void ember(VertexSink sink, Frame f, Vec3 center, int i, double age) {
        double t = age / (26 + i % 8 * 5);
        if (t >= 1) return;
        double angle = i * 2.4;
        double radial = (1.65 + i % 11 * .57) * (1 - Math.pow(1 - t, 4));
        double lift = (6 + i % 9 * 2.36) * t * (1 - t) - t;
        Vec3 tip = center.add(Math.cos(angle) * radial, lift, Math.sin(angle) * radial);
        var tail = tip.add(-Math.cos(angle) * .92 * (1 - t), (t - .5) * .6, -Math.sin(angle) * .92 * (1 - t));
        var normal = tip.subtract(tail).cross(f.up().cross(f.right())).normalize();
        line(sink, tip, tail, normal.scale(.043), fade(0xff5811, .53 * (1 - t)));
        line(sink, tip, tail, normal.scale(.014), fade(0xffca4c, 1 - t));
        spark(sink, f, tip, .042, fade(0xffe6a1, 1 - t * t));
    }
}
