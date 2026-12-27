package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.world.phys.Vec3;

final class StrikeBody {
    private static final double[] STATION = {0, .018, .05, .103, .177, .267, .39, .404, .43, .69,
            .94, 1.16, 1.46, 1.81, 2.08, 2.31, 2.47, 2.6, 2.63, 2.72, 2.78};
    private static final double[] RADIUS = {0, .066, .106, .149, .181, .204, .219, .22, .222, .234,
            .237, .233, .222, .212, .204, .191, .175, .157, .155, .14, .117};
    private static final int[] COLOR = {0xbcbab1, 0xc3c1b6, 0xd0cec1, 0xd6d4c7, 0xdad7ca, 0xdad7ca,
            0x585852, 0xa39e91, 0xc5c1b4, 0xc8c5b9, 0xc9c6ba, 0xc9c6ba, 0xc8c5b8, 0xc3c0b4,
            0xbebbac, 0xb7b5a7, 0xaca99f, 0x5e605c, 0x99978c, 0x676863};

    static void build(StrikeMesh mesh) {
        int sides = mesh.fine ? 32 : 12;
        for (int i = 1; i < STATION.length; i++) {
            for (int j = 0; j < sides; j++) {
                double a = Math.TAU * j / sides;
                double b = Math.TAU * (j + 1) / sides;
                int color = COLOR[i - 1];
                if (i > 8 && i < 17 && (j == sides / 2 || j == sides / 2 - 1)) color = 0xa39f92;
                corner(mesh, i - 1, a, color);
                corner(mesh, i, a, color);
                corner(mesh, i, b, color);
                corner(mesh, i - 1, b, color);
            }
        }
        if (!mesh.fine) return;
        for (int sign : new int[]{-1, 1}) {
            double theta = sign * Math.PI * .5;
            band(mesh, .57, .81, theta - .16, theta + .16, .002, 0x575950);
            for (int j = 0; j < 5; j++) {
                double x = .582 + j * .046;
                band(mesh, x, x + .023, theta - .13, theta + .13, .004, 0x98998f);
            }
            band(mesh, .45, .55, theta + .29, theta + .32, .003, 0x9a6850);
        }
        finish(mesh);
        hatch(mesh, 1.03, 1.56, 0, .41);
        hatch(mesh, 1.87, 2.28, 0, .32);
        hatch(mesh, .8, 1.32, Math.PI, .36);
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            band(mesh, .434, .451, angle - .034, angle + .034, .003, 0x73736e);
        }
        for (int i = 0; i < 6; i++) {
            double x = 2.33 + i * .039;
            band(mesh, x, x + .018, -.33, .33, .003, 0x43453e);
        }
    }

    private static void finish(StrikeMesh mesh) {
        for (int sign : new int[]{-1, 1}) {
            double a = sign * 1.14;
            band(mesh, .852, 1.01, a - .16, a + .16, .006, 0x635e51);
            band(mesh, .861, 1.001, a - .12, a + .12, .008, 0xd9c699);
            for (int i = 0; i < 4; i++) {
                double x = .877 + i * .031;
                band(mesh, x, x + .012, a - .085, a + .085, .01, 0x4c4943);
            }
            double seam = sign * .63;
            band(mesh, .45, .94, seam, seam + .033, .004, 0x777368);
            band(mesh, .94, 1.46, seam, seam + .033, .005, 0x807d72);
            band(mesh, 1.46, 2.45, seam, seam + .033, .004, 0x76746c);
            for (int i = 0; i < 10; i++) {
                double x = .52 + .191 * i;
                band(mesh, x, x + .015, seam - .079, seam - .015, .006, 0x666356);
            }
        }
        band(mesh, .259, .268, -Math.PI, Math.PI, .003, 0x918b7d);
        band(mesh, 1.78, 1.79, -1.12, 1.12, .004, 0x727266);
        band(mesh, 1.78, 1.79, 2, 4.28, .004, 0x727266);
    }

    private static void corner(StrikeMesh mesh, int i, double theta, int color) {
        int from = Math.max(0, i - 1);
        int to = Math.min(STATION.length - 1, i + 1);
        double slope = (RADIUS[from] - RADIUS[to]) / (STATION[to] - STATION[from]);
        double y = Math.cos(theta);
        double z = Math.sin(theta);
        var normal = i == 0 ? new Vec3(-1, 0, 0) : new Vec3(slope, y, z / .91).normalize();
        mesh.vertex(new Vec3(STATION[i], y * RADIUS[i], z * RADIUS[i] * .91), normal, color);
    }

    private static Vec3 surface(double x, double angle, double offset) {
        int i = 1;
        while (STATION[i] < x) i++;
        double f = (x - STATION[i - 1]) / (STATION[i] - STATION[i - 1]);
        double r = RADIUS[i - 1] + f * (RADIUS[i] - RADIUS[i - 1]) + offset;
        return new Vec3(x, r * Math.cos(angle), r * .91 * Math.sin(angle));
    }

    private static void band(StrikeMesh mesh, double x, double end, double a, double b, double offset, int color) {
        int steps = (int)Math.ceil((b - a) * 8);
        for (int i = 0; i < steps; i++) {
            double t = a + (b - a) * i / steps;
            double u = a + (b - a) * (i + 1) / steps;
            Vec3 n = new Vec3(0, Math.cos((t + u) / 2), Math.sin((t + u) / 2));
            mesh.panel(surface(x, t, offset), surface(end, t, offset),
                    surface(end, u, offset), surface(x, u, offset), n, color);
        }
    }

    private static void hatch(StrikeMesh mesh, double start, double end, double angle, double w) {
        band(mesh, start, end, angle - w, angle + w, .004, 0x686b63);
        band(mesh, start + .011, end - .011, angle - w + .052, angle + w - .052, .006, 0xb6b5ab);
        for (double x : new double[]{start + .033, end - .052}) {
            for (int sign : new int[]{-1, 1}) {
                double a = angle + sign * (w - .14);
                band(mesh, x, x + .017, a - .04, a + .04, .009, 0x666860);
            }
        }
    }
}
