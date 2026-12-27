package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.Frame;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;

import static ru.he3hauka.toolvisuals.client.effects.FxMesh.*;

final class StrikePlume {
    private static final double[] X = new double[12];
    private static final double[] Y = new double[12];

    static {
        for (int i = 0; i < X.length; i++) {
            X[i] = Math.cos(i * Math.TAU / X.length);
            Y[i] = Math.sin(i * Math.TAU / X.length);
        }
    }

    static void puff(VertexSink sink, Frame f, Vec3 p, double w, double h, int seed, int color, int edge) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) return;
        Vec3 first = null;
        Vec3 last = null;
        for (int i = 0; i <= 12; i++) {
            int k = i % 12;
            double radius = seed == 0 ? 1 : .86 + ((seed * 137 + k * 57 + k * k * 13) & 31) * .009;
            var point = i == 12 ? first : p.add(f.right().scale(w * X[k] * radius)).add(f.up().scale(h * Y[k] * radius));
            if (i == 0) first = point;
            else {
                vertex(sink, p, color);
                vertex(sink, last, edge);
                vertex(sink, point, edge);
                vertex(sink, p, color);
            }
            last = point;
        }
    }

    private static void vertex(VertexSink sink, Vec3 p, int color) {
        sink.vertex((float)p.x, (float)p.y, (float)p.z, color);
    }

    static void bloom(VertexSink sink, Frame f, Vec3 center, double age, boolean crowded) {
        double flash = Math.max(0, 1 - age / 7);
        if (flash > 0) {
            double radius = 2.4 + (1 - flash) * 2.7;
            puff(sink, f, center, radius, radius, 0, fade(0xffcd6a, .86 * flash), 0xff5811);
            puff(sink, f, center, radius * 1.53, .25, 0, fade(0xfff8d7, .83 * flash), 0xffac29);
            puff(sink, f, center, 1.8, 1.8, 0, fade(0xfffdec, flash), 0xffce42);
        }
        for (int i = 0; i < (crowded ? 12 : 32); i++) {
            double delay = (i * 11 % 17) * .32;
            double t = (age - delay) / (52 + i % 5 * 4);
            if (t <= 0 || t >= 1) continue;
            double push = 1 - Math.exp(-13 * t);
            double a = i * 2.4 + t * .85;
            double r = (.43 + (i * 7 % 13) * .164) * push;
            double lift = -.38 + (.2 + i % 6 * .2) * push + (2.9 + i % 7 * .76) * t;
            Vec3 p = center.add(r * Math.cos(a) + 1.45 * t, lift, r * Math.sin(a));
            double size = .32 + Math.sqrt(push) * (1.03 + i % 4 * .145) + .47 * t;
            double opacity = Math.min(1, (1 - t) * 2.1) * (1 - .38 * t);
            double heat = Math.max(0, 1 - t * (2.36 + i % 3 * .55));
            int soot = i % 2 == 0 ? 0x242123 : 0x514b44;
            puff(sink, f, p, size, size * 1.1, i + 1, fade(soot, .93 * opacity), 0x77746f);
            var rim = p.add(f.up().scale(size * .38)).add(f.right().scale(-size * .15));
            puff(sink, f, rim, size * .72, size * .74, i + 3, fade(0x9a8b7b, .45 * opacity), 0x676059);
            if (heat <= 0) continue;
            var fire = p.add(0, -.19 * push, 0);
            double core = size * (.66 + heat * .6);
            puff(sink, f, fire, core, core, i + 7, fade(0xff5108, Math.sqrt(heat)), 0xe83905);
            puff(sink, f, fire, core * .81, core * .84, i + 3, fade(0xffbb29, heat), 0xff5905);
            puff(sink, f, fire, core * .55, core * .61, i + 2, fade(0xfff6bd, heat * heat), 0xffb716);
        }
    }

    static void pressure(VertexSink sink, Frame f, Vec3 center, double age, boolean crowded) {
        double wave = age / 23;
        if (wave >= 1) return;
        double r = .22 + 7.15 * (1 - Math.exp(-4.2 * wave));
        double strength = (1 - wave) * (1 - wave);
        if (wave < .6) {
            ring(sink, center.add(0, -.66, 0), r, .21, fade(0xffe6c6, .48 * strength), 60);
            ring(sink, center.add(0, -.55, 0), r * .88, .08, fade(0xff9a47, .64 * strength), 52);
        }
        for (int i = 0; i < (crowded ? 16 : 42); i++) {
            double a = i * 2.4;
            double radius = r * (.77 + i % 7 * .036);
            double height = .24 + wave * (1 + i % 5 * .35);
            var p = center.add(Math.cos(a) * radius, -.71 + height * .32, Math.sin(a) * radius);
            puff(sink, f, p, .58 + 1.1 * wave, height, i + 3, fade(0xd3af88, .81 * strength), 0x907450);
        }
    }
}
