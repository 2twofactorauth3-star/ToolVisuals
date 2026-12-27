package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;
import ru.he3hauka.toolvisuals.client.effects.StrikeMesh.Corner;

record StrikeHull(VertexSink sink, Vec3 origin, Vec3 back, Vec3 up, Vec3 side) {
    private static final Vec3 SUN = new Vec3(-.44, .81, .39).normalize();
    private static final Corner[] NEAR = bake(true);
    private static final Corner[] FAR = bake(false);
    private static final Corner[] PROP = StrikeMotor.blades();

    private static Corner[] bake(boolean fine) {
        var mesh = new StrikeMesh(fine);
        StrikeBody.build(mesh);
        StrikeWing.build(mesh);
        StrikeMotor.build(mesh);
        return mesh.bake();
    }

    void draw(double age) {
        emit(origin.lengthSqr() < 24 * 24 ? NEAR : FAR, 255);
        rotor(angle(age)).emit(PROP, 255);
    }

    private static double angle(double age) {
        return age * (1.84 + .0021 * age);
    }

    void blur(double age) {
        int count = origin.lengthSqr() < 24 * 24 ? 4 : 1;
        for (int i = 1; i <= count; i++) rotor(angle(age) - .145 * i).emit(PROP, 35 - i * 7);
    }

    private StrikeHull rotor(double theta) {
        double c = Math.cos(theta);
        double s = Math.sin(theta);
        return new StrikeHull(sink, origin, back, up.scale(c).subtract(side.scale(s)), side.scale(c).add(up.scale(s)));
    }

    private Vec3 local(Vec3 world) {
        return new Vec3(world.dot(back), world.dot(up), world.dot(side));
    }

    private void emit(Corner[] mesh, int alpha) {
        Vec3 light = local(SUN);
        Vec3 eye = local(origin).scale(-1).subtract(new Vec3(1.7, 0, 0)).normalize();
        Vec3 halfway = eye.add(light).normalize();
        for (var corner : mesh) {
            Vec3 p = corner.point();
            double x = origin.x + back.x * p.x + up.x * p.y + side.x * p.z;
            double y = origin.y + back.y * p.x + up.y * p.y + side.y * p.z;
            double z = origin.z + back.z * p.x + up.z * p.y + side.z * p.z;
            Vec3 normal = corner.normal();
            double sky = normal.x * back.y + normal.y * up.y + normal.z * side.y;
            double diffuse = Math.max(0, normal.dot(light));
            double specular = Math.max(0, normal.dot(halfway));
            specular *= specular;
            specular *= specular;
            specular *= specular;
            specular *= specular;
            double grime = 1 - .24 * Math.clamp((p.x - 2.23) * 1.6, 0, 1)
                    * Math.max(0, 1 - Math.abs(p.z) * 2.25);
            double join = 1 - .16 * Math.max(0, 1 - Math.abs(Math.abs(p.z) - .21) * 7)
                    * Math.max(0, 1 - Math.abs(p.y) * 6);
            double brightness = (.64 + .14 * sky + .37 * diffuse) * grime * join;
            double shine = specular * (corner.color() < 0x888888 ? 49 : 29);
            int color = shade(corner.color(), brightness, shine, sky, alpha);
            sink.vertex((float)x, (float)y, (float)z, color);
        }
    }

    private static int shade(int rgb, double light, double shine, double sky, int alpha) {
        int red = Math.min(255, (int)((rgb >> 16) * light + shine));
        int green = Math.min(255, (int)((rgb >> 8 & 255) * light + shine));
        int blue = Math.min(255, (int)((rgb & 255) * light + shine + 6 - 5 * sky));
        return alpha << 24 | red << 16 | green << 8 | blue;
    }
}
