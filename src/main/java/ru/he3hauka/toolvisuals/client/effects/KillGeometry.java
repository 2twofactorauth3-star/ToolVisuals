package ru.he3hauka.toolvisuals.client.effects;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.Frame;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;

import static ru.he3hauka.toolvisuals.client.effects.FxMesh.*;

public final class KillGeometry {
    public static void emit(List<KillEffects.Burst> bursts, Frame frame, VertexSink sink) {
        solid(bursts, frame, sink);
        translucent(bursts, frame, sink);
    }

    public static boolean approaching(List<KillEffects.Burst> bursts, double time) {
        for (var burst : bursts) {
            double age = time - burst.start();
            if (burst.style() == 0 && age >= 0 && age < KillEffects.IMPACT) return true;
        }
        return false;
    }

    public static void solid(List<KillEffects.Burst> bursts, Frame frame, VertexSink sink) {
        for (var burst : bursts) {
            double age = frame.time() - burst.start();
            if (burst.style() != 0 || age < 0 || age >= KillEffects.IMPACT) continue;
            var center = burst.center().subtract(frame.camera());
            StrikeModel.pose(sink, center, burst.approach(), age).draw(age);
        }
    }

    public static void translucent(List<KillEffects.Burst> bursts, Frame frame, VertexSink sink) {
        for (var burst : bursts) {
            double age = frame.time() - burst.start();
            if (age < 0 || age >= burst.duration()) continue;
            var center = burst.center().subtract(frame.camera());
            switch (burst.style()) {
                case 0 -> {
                    if (age < KillEffects.IMPACT) StrikeModel.wake(sink, frame, center, burst.approach(), age);
                    else StrikeImpact.draw(sink, frame, center, age - KillEffects.IMPACT, burst.wreckage());
                }
                case 1 -> lightning(frame, sink, center, age);
                case 2 -> shards(frame, sink, center, age / 42, false);
                case 3 -> shards(frame, sink, center, age / 42, true);
                case 4 -> soul(frame, sink, center, age / 42);
            }
        }
    }

    private static void lightning(Frame frame, VertexSink sink, Vec3 center, double age) {
        if (age > 20) return;
        Vec3 start = center.add(0, -.8, 0);
        for (int i = 1; i <= 13; i++) {
            double a = i * 91 + Math.floor(age / 3);
            Vec3 end = center.add(.45 * Math.sin(a), i * .6 - .8, .42 * Math.cos(a * 2));
            line(sink, start, end, frame.right().scale(.16), fade(0x875fff, .5 - age / 40));
            line(sink, start, end, frame.right().scale(.045), fade(0xe4fdff, 1 - age / 20));
            start = end;
        }
    }

    private static void shards(Frame frame, VertexSink sink, Vec3 center, double t, boolean petals) {
        for (int i = 0; i < 32; i++) {
            double a = i * 2.4 + (petals ? t * 3 : 0);
            double r = (1 - Math.pow(1 - t, 3)) * (.6 + i % 6 * .23);
            double height = (2.1 + i % 7 * .41) * t - 3 * t * t;
            Vec3 p = center.add(r * Math.cos(a), height, r * Math.sin(a));
            Vec3 x = frame.right().scale(.09 * Math.cos(i + t * 12));
            Vec3 y = frame.up().scale(petals ? .07 : .22);
            int color = petals ? (i % 2 == 0 ? 0xff8eb6 : 0xffccdf) : (i % 2 == 0 ? 0x86fff9 : 0xa784ff);
            face(sink, p.add(x), p.add(y), p.subtract(x), p.subtract(y), fade(color, 1 - t * t));
        }
    }

    private static void soul(Frame frame, VertexSink sink, Vec3 center, double t) {
        Vec3 p = center.add(0, 3.6 * t, 0);
        int color = fade(0xacfff2, .75 * (1 - t));
        spark(sink, frame, p.add(0, .6, 0), .23, color);
        line(sink, p.add(0, -.35, 0), p.add(0, .36, 0), frame.right().scale(.22), color);
        for (int i = -1; i <= 1; i += 2) {
            Vec3 side = frame.right().scale(i);
            line(sink, p.add(side.scale(.31)).add(0, .36, 0), p.add(side.scale(.42)).add(0, -.25, 0),
                    side.scale(.085), color);
            line(sink, p.add(side.scale(.12)).add(0, -.35, 0), p.add(side.scale(.12)).add(0, -.85, 0),
                    side.scale(.095), color);
        }
    }
}
