package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.Frame;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;

final class StrikeModel {
    static Vec3 approach(Vec3 forward, Vec3 side, int actor) {
        return forward.scale(55).add(side.scale((actor & 1) == 0 ? 16 : -16)).add(0, 17, 0);
    }

    static Vec3 position(Vec3 center, Vec3 approach, double age) {
        double t = Math.clamp(age / KillEffects.IMPACT, 0, 1);
        if (t == 0) return center.add(approach);
        if (t == 1) return center;
        Vec3 lateral = new Vec3(-approach.z, 0, approach.x).normalize();
        double bend = Math.sin(t * Math.PI);
        double range = approach.horizontalDistance();
        double distance = (1 - t) * (1 + t * .24);
        double sweep = .073 * Math.sin(t * Math.TAU) - .095 * bend;
        double drop = (1 - t) * (1 + t * .65);
        return center.add(approach.x * distance, approach.y * drop, approach.z * distance)
                .add(lateral.scale(sweep * range));
    }

    static StrikeHull pose(VertexSink sink, Vec3 center, Vec3 approach, double age) {
        Vec3 nose = position(center, approach, age);
        Vec3 back = position(center, approach, age - .1).subtract(position(center, approach, age + .1)).normalize();
        Vec3 side = back.cross(new Vec3(0, 1, 0)).normalize();
        double t = age / KillEffects.IMPACT;
        double bank = .45 * Math.sin(t * Math.TAU) - .14 * Math.sin(t * Math.PI)
                + .026 * Math.sin(age * .37) + .015 * Math.sin(age * .8);
        side = side.scale(Math.cos(bank)).add(side.cross(back).scale(Math.sin(bank)));
        Vec3 up = side.cross(back);
        return new StrikeHull(sink, nose, back, up, side);
    }

    static void wake(VertexSink sink, Frame frame, Vec3 center, Vec3 approach, double age) {
        var hull = pose(sink, center, approach, age);
        hull.blur(age);
        for (int i = 1; i <= 21 && i * .38 < age; i++) {
            double at = age - i * .38;
            Vec3 axis = position(center, approach, Math.max(0, at - .1))
                    .subtract(position(center, approach, at + .1)).normalize();
            Vec3 trail = position(center, approach, at).add(axis.scale(3.2))
                    .add(0, .003 * i * Math.sin(i + age * .44), 0);
            StrikePlume.puff(sink, frame, trail, .072 + .013 * i, .06 + .009 * i, i,
                    FxMesh.fade(0x807d72, .29 * (1 - i / 22d)), 0xc5c1b4);
        }
    }
}
