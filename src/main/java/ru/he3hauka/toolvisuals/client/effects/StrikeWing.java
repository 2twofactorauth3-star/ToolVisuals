package ru.he3hauka.toolvisuals.client.effects;

import net.minecraft.world.phys.Vec3;

record StrikeWing(StrikeMesh mesh, int sign) {
    private static final double[] SPAN = {.078, .153, .196, .245, .33, .515, .525, .78, 1.125, 1.138,
            1.42, 1.572, 1.59, 1.653, 1.69};
    private static final double[] SIMPLE = {.078, .196, .33, .78, 1.138, 1.59, 1.69};
    private static final double[] CHORD = {0, .018, .06, .165, .345, .61, .8, .825, .861, .94, 1};
    private static final double[] TOP = {0, .48, .72, .92, 1, .77, .44, .36, .34, .235, .09};
    private static final double[] BASE = {0, -.34, -.49, -.62, -.7, -.59, -.43, -.35, -.35, -.29, -.17};

    static void build(StrikeMesh mesh) {
        new StrikeWing(mesh, -1).build();
        new StrikeWing(mesh, 1).build();
    }

    private void build() {
        var spans = mesh.fine ? SPAN : SIMPLE;
        for (int j = 1; j < spans.length; j++) {
            double left = spans[j - 1];
            double right = spans[j];
            for (int i = 1; i < CHORD.length; i++) {
                skin(left, right, i, TOP);
                skin(left, right, i, BASE);
            }
            mesh.panel(rib(left, 10, TOP), rib(right, 10, TOP), rib(right, 10, BASE),
                    rib(left, 10, BASE), StrikeMesh.X, 0x514f48);
        }
        fin(1);
        fin(-1);
        if (!mesh.fine) return;
        for (int side : new int[]{1, -1}) {
            double[] surface = side > 0 ? TOP : BASE;
            details(surface);
            for (double z : new double[]{.42, .94, 1.46}) {
                hinge(z, surface);
            }
            for (int i = 0; i < 3; i++) {
                double t = .46 + .048 * i;
                marking(.835, 1.024, t, t + .022, surface, 0x454947);
            }
            marking(1.447, 1.48, .13, .57, surface, 0x77786e);
            marking(1.503, 1.529, .13, .57, surface, 0x77786e);
            for (int i = 0; i < 7; i++) {
                double z = .57 + .075 * i;
                marking(z, z + .016, .764, .776, surface, 0x77756b);
            }
        }
    }

    private void details(double[] surface) {
        for (double z : new double[]{.334, .793, 1.306}) {
            marking(z, z + .009, .055, .797, surface, 0x686b63);
            marking(z + .009, z + .015, .07, .79, surface, 0xd8d5c6);
        }
        for (double z : new double[]{.35, .48, .62, .77, .97, 1.17, 1.37}) {
            marking(z, z + .03, .061, .073, surface, 0x908878);
        }
        marking(1.17, 1.32, .475, .645, surface, 0x555850);
        marking(1.185, 1.305, .49, .63, surface, 0xc3bfb1);
        marking(1.21, 1.282, .536, .558, surface, 0x846a54);
        marking(.55, .773, .862, .875, surface, 0x65665c);
        marking(.82, 1.085, .862, .875, surface, 0x65665c);
        for (int j = 0; j < 5; j++) {
            double z = .374 + j * .019;
            marking(z, z + .009, .39, .468, surface, 0x525850);
        }
    }

    private Vec3 rib(double z, int i, double[] surface) {
        double lead = .387 + 1.202 * z;
        double aft = 2.826 + .029 * z;
        double thickness = .107 - z * .041 + .082 * Math.exp(-Math.max(0, z - .12) * 11);
        double rise = .024 * z - .026;
        return new Vec3(lead + (aft - lead) * CHORD[i], thickness * surface[i] + rise, sign * z);
    }

    private void skin(double z, double end, int i, double[] surface) {
        boolean top = surface == TOP;
        int color = top ? 0xcac8bb : 0xb1b1a6;
        if (i <= 2) color = top ? 0xd5d3c7 : 0xbebcaf;
        if (i > 7) color = top ? 0xb5b6ae : 0x9ea199;
        if (i <= 1) color = 0x99978c;
        if (i == 10) color = 0x828579;
        if (end < .25) color = 0x87887f;
        else if (i > 2 && i < 7 && end < .526) color = top ? 0xb9b8a9 : 0x9c9b8d;
        if (end >= 1.69) color = 0x61635f;
        if (i == 7) color = 0x454944;
        if (end - z < .021) color = 0x73756d;
        mesh.panel(rib(z, i - 1, surface), rib(end, i - 1, surface), rib(end, i, surface), rib(z, i, surface),
                top ? StrikeMesh.Y : StrikeMesh.Y.scale(-1), color);
    }

    private Vec3 mark(double z, double t, double[] surface) {
        int i = 1;
        while (t > CHORD[i]) i++;
        double f = (t - CHORD[i - 1]) / (CHORD[i] - CHORD[i - 1]);
        return rib(z, i - 1, surface).lerp(rib(z, i, surface), f).add(0, surface == TOP ? .003 : -.003, 0);
    }

    private void marking(double z, double end, double t, double u, double[] surface, int color) {
        for (double edge : CHORD) {
            double next = Math.min(edge, u);
            if (next <= t) continue;
            mesh.panel(mark(z, t, surface), mark(end, t, surface), mark(end, next, surface),
                    mark(z, next, surface), StrikeMesh.Y.scale(surface == TOP ? 1 : -1), color);
            t = next;
        }
    }

    private void hinge(double z, double[] surface) {
        var p = mark(z, .816, surface);
        mesh.box(p, .089, .018, .056, 0x717269);
        mesh.box(p.add(0, surface == TOP ? .01 : -.01, 0), .026, .016, .061, 0x4c504d);
    }

    private Vec3 finPoint(double t, int vertical, boolean trailing, int side) {
        double z = 1.676 + .049 * t + side * (.019 - .011 * t);
        double height = vertical > 0 ? .426 : -.264;
        double x = trailing ? 2.88 + t * .064 : 2.385 + t * (vertical > 0 ? .404 : .338);
        return new Vec3(x, .014 + height * t, z * sign);
    }

    private void fin(int vertical) {
        double[] steps = {0, .12, .68, .71, .91, 1};
        for (int i = 1; i < steps.length; i++) {
            double t = steps[i - 1];
            double u = steps[i];
            for (int s : new int[]{-1, 1}) {
                int rgb = switch (i) {
                    case 1 -> 0x84867c;
                    case 3 -> 0x736d5b;
                    case 5 -> 0x454942;
                    default -> 0xbabbb1;
                };
                mesh.panel(finPoint(t, vertical, false, s), finPoint(t, vertical, true, s),
                        finPoint(u, vertical, true, s), finPoint(u, vertical, false, s),
                        StrikeMesh.Z.scale(s * sign), rgb);
                mesh.panel(finPoint(t, vertical, s > 0, -1), finPoint(t, vertical, s > 0, 1),
                        finPoint(u, vertical, s > 0, 1), finPoint(u, vertical, s > 0, -1),
                        StrikeMesh.X.scale(s), 0x62645c);
            }
        }
        mesh.panel(finPoint(1, vertical, false, -1), finPoint(1, vertical, false, 1),
                finPoint(1, vertical, true, 1), finPoint(1, vertical, true, -1), StrikeMesh.Y.scale(vertical), 0x484a44);
    }
}
