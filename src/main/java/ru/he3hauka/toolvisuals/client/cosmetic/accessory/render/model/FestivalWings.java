package ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.model;

import ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.AccessoryMesh.Builder;
import static ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.model.MeshPrimitives.*;

final class FestivalWings {
    private FestivalWings() {}

    private static int hinge(Builder b, boolean far) {
        pipe(b, t -> p(.025 + .38 * t, .12 - .25 * t, .14 + .07 * t), far ? 1 : 4, far ? 4 : 9, .044, 1);
        gem(b, p(.38, -.04, .21), p(.46, -.24, .24), .067, far ? 4 : 9, 6);
        return b.mark();
    }

    static int aurora(Builder b, boolean far) {
        int split = hinge(b, far);
        for (int i = 0; i < 5; i++) {
            double band = i * .17;
            Curve ribbon = t -> p(.39 + t * (1.12 - band * .42),
                    -.13 + t * (band * 1.65 - .8) + .13 * Math.sin(t * Math.TAU), .2 + .19 * t + .05 * Math.sin(8 * t + band));
            tube(b, ribbon, far ? 7 : 26, far ? 3 : 7, t -> .01 + .046 * Math.sin(Math.PI * t), 1, 7 - i);
            if (!far) gem(b, ribbon.at(.9), ribbon.at(1), .048, 6, 7);
        }
        return split;
    }

    static int solar(Builder b, boolean far) {
        int split = hinge(b, far);
        var center = p(.62, -.16, .23);
        torus(b, center, p(0, 0, 1), .23, .037, far ? 10 : 30, far ? 3 : 8, 3);
        for (int i = -5; i <= 5; i++) {
            double a = i * .29;
            var ray = p(Math.cos(a), Math.sin(a), .15);
            gem(b, center.add(ray.multiply(.18)), center.add(ray.multiply(i % 2 == 0 ? .92 : .66)),
                    .072, far ? 3 : 8, 4 + Math.abs(i % 4));
            if (!far) gem(b, center, center.add(ray.multiply(.18)), .025, 5, 6);
        }
        return split;
    }

    static int lunar(Builder b, boolean far) {
        int split = hinge(b, far);
        for (int i = 0; i < 2; i++) {
            double radius = .49 + .19 * i;
            tube(b, t -> p(.43 + radius * Math.sin(Math.PI * t), -.12 + radius * Math.cos(Math.PI * t),
                    .19 + .2 * t), far ? 9 : 34, far ? 4 : 9,
                    t -> .004 + .063 * Math.sin(Math.PI * t), 2 + i, 7);
        }
        gem(b, p(.62, .09, .26), p(.62, -.38, .26), .118, far ? 4 : 8, 7);
        return split;
    }

    static int petal(Builder b, boolean far) {
        int split = hinge(b, far);
        for (int i = 0; i < 7; i++) {
            double angle = .43 * i - 1.43;
            var root = p(.4, -.14, .22);
            var tip = root.add(p(.85 * Math.cos(angle), .87 * Math.sin(angle), .12 + .06 * (i % 2)));
            feather(b, root, tip, .16, .055, far ? 4 : 14, far ? 4 : 9, i + 1);
            if (!far) pipe(b, t -> mix(root, tip, t * .84).add(p(0, 0, .046)), 6, 4, .009, 7);
        }
        return split;
    }
}
