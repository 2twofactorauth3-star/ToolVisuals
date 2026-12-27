package ru.he3hauka.toolvisuals.client.cosmetic.companion;

import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.Frame;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;

final class AuraParticles {
    static void draw(CompanionScene scene, Frame f, VertexSink out) {
        Vec3 root = scene.center().subtract(f.camera());
        double t = scene.time() * scene.speed();
        for (int i = 0; i < scene.count(); i++) {
            double u = (double)i / scene.count();
            double a = t * 1.7 + u * Math.TAU;
            double pulse = .5 + .5 * Math.sin(3.2 * t + i * 7.3);
            double r = scene.radius();
            double y = 1 + .55 * Math.sin(a + t);
            double opacity = .55 + .45 * pulse;
            switch (scene.aura()) {
                case 1 -> y = .96 + .65 * Math.sin(a * 2 + t);
                case 2 -> {
                    double rise = (u + t * .36) % 1;
                    y = .08 + 1.96 * rise;
                    a = 4 * Math.PI * rise - t + Math.PI * (i % 2);
                    opacity = Math.sin(Math.PI * rise);
                }
                case 3 -> {
                    a = i * 2.4 + .44 * Math.sin(t + i);
                    y = 1 + .86 * Math.sin(t * .81 + i * 1.7);
                    r *= .83 + .28 * Math.sin(t * 2 + i * 3);
                    opacity = pulse;
                }
                case 4 -> {
                    double wave = (t * .7 + .5 * (i % 2)) % 1;
                    y = .07 + wave * .42;
                    r *= .36 + .8 * wave;
                    opacity = Math.sin(Math.PI * wave);
                }
            }
            Vec3 p = root.add(Math.cos(a) * r, y, Math.sin(a) * r);
            double size = .016 + .015 * pulse;
            glint(out, f, p, size * 2.5, scene.tint(), opacity * .19);
            glint(out, f, p, size, scene.tint(), opacity);
            glint(out, f, p, size * .5, 0xffffff, opacity * .87);
        }
    }

    private static void glint(VertexSink out, Frame f, Vec3 p, double size, int tint, double alpha) {
        int color = (int)(alpha * 255) << 24 | tint & 0xffffff;
        Vec3 x = f.right().scale(size);
        Vec3 y = f.up().scale(size * 1.42);
        vertex(out, p.add(x), color);
        vertex(out, p.add(y), color);
        vertex(out, p.subtract(x), color);
        vertex(out, p.subtract(y), color);
    }

    private static void vertex(VertexSink out, Vec3 p, int color) {
        out.vertex((float)p.x, (float)p.y, (float)p.z, color);
    }
}
