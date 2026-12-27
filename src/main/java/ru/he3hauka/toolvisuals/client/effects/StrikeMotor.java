package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.world.phys.Vec3;

final class StrikeMotor {
    static void build(StrikeMesh mesh) {
        collar(mesh, 2.74, 2.81, .144, .125, 0x4e514f);
        collar(mesh, 2.81, 3.056, .114, .098, 0x343936);
        collar(mesh, 3.056, 3.107, .101, .088, 0x8c877c);
        collar(mesh, 3.107, 3.193, .059, .053, 0x353934);
        collar(mesh, 3.19, 3.238, .072, .07, 0x555957);
        collar(mesh, 3.238, 3.272, .062, .037, 0xaaa79c);
        for (int sign : new int[]{-1, 1}) {
            mesh.box(new Vec3(2.94, .012, .145 * sign), .207, .128, .18, 0x343633);
            if (!mesh.fine) continue;
            for (int i = 0; i < 6; i++) {
                double x = 2.848 + i * .035;
                mesh.box(new Vec3(x, .012, .171 * sign), .012, .149, .156, 0x8c8a80);
            }
            mesh.box(new Vec3(2.935, .012, .253 * sign), .196, .119, .017, 0x555750);
            mesh.box(new Vec3(2.935, .012, .266 * sign), .155, .083, .014, 0x79796e);
            Vec3 elbow = new Vec3(2.89, -.122, sign * .167);
            mesh.tube(new Vec3(2.898, 0, sign * .136), elbow, .031, .031, 0x56493d, -1, 8);
            mesh.tube(elbow, new Vec3(3.086, -.124, sign * .19), .036, .032, 0x716356, 0x1d1b19, 10);
            mesh.tube(new Vec3(2.75, .096, .068 * sign), new Vec3(3.06, .048, .11 * sign),
                    .014, .014, 0x9b9989, 0x68675f, 6);
        }
    }

    private static void collar(StrikeMesh mesh, double x, double end, double r, double tip, int color) {
        mesh.tube(new Vec3(x, 0, 0), new Vec3(end, 0, 0), r, tip, color, color, mesh.fine ? 16 : 8);
    }

    static StrikeMesh.Corner[] blades() {
        var mesh = new StrikeMesh(true);
        double[] span = {.045, .134, .27, .428, .482, .512};
        double[] width = {.021, .049, .053, .038, .034, .019};
        for (int sign : new int[]{-1, 1}) {
            for (int i = 1; i < span.length; i++) {
                int rgb = i == 5 ? 0xb9ac87 : 0x292c2b;
                var a = blade(sign, span[i - 1], width[i - 1]);
                var b = blade(sign, span[i], width[i]);
                var c = blade(sign, span[i], -width[i]);
                var d = blade(sign, span[i - 1], -width[i - 1]);
                var lip = new Vec3(.011, 0, 0);
                mesh.panel(a, b, c, d, StrikeMesh.X.scale(-1), rgb);
                mesh.panel(a.add(lip), b.add(lip), c.add(lip), d.add(lip), StrikeMesh.X, rgb);
                mesh.panel(a, b, b.add(lip), a.add(lip), StrikeMesh.Y.scale(sign), 0x666961);
                mesh.panel(c, d, d.add(lip), c.add(lip), StrikeMesh.Y.scale(-sign), 0x333635);
                if (i == 5) mesh.panel(b, c, c.add(lip), b.add(lip), StrikeMesh.Z.scale(sign), rgb);
            }
        }
        return mesh.bake();
    }

    private static Vec3 blade(int sign, double z, double y) {
        return new Vec3(3.21 + y * (.64 - .84 * z), sign * (y - .21 * z * z), sign * z);
    }
}
