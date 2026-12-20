package ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.model;

import ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.AccessoryMesh.Builder;
import static ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.model.MeshPrimitives.*;

final class FestivalHeads {
    private FestivalHeads() {}

    private static void band(Builder b, boolean far) {
        torus(b, p(0, -.49, 0), p(0, 1, 0), .346, .023, far ? 12 : 32, far ? 4 : 9, 2);
    }

    static void rabbit(Builder b, boolean far) {
        for (int side : new int[]{-1, 1}) {
            var root = p(side * .135, -.48, .02);
            var tip = p(side * .25, -1.02, side * .06);
            feather(b, root, tip, .093, .05, far ? 5 : 17, far ? 4 : 9, 1);
            var offset = p(0, 0, -.04);
            feather(b, mix(root, tip, .12).add(offset), mix(root, tip, .89).add(offset),
                    .05, .021, far ? 4 : 13, far ? 4 : 7, 7);
        }
    }

    static void sunrise(Builder b, boolean far) {
        band(b, far);
        for (int i = -5; i <= 5; i++) {
            double a = i * .29;
            var ray = p(Math.sin(a), -Math.cos(a), 0);
            var center = p(0, -.43, .23);
            gem(b, center.add(ray.multiply(.25)), center.add(ray.multiply(i % 2 == 0 ? .51 : .4)),
                    .058, far ? 3 : 9, 5 + Math.abs(i % 3));
        }
    }

    static void moon(Builder b, boolean far) {
        band(b, far);
        tube(b, t -> p(.155 * Math.cos(4.66 * t + .83), -.71 + .155 * Math.sin(4.66 * t + .83), -.1),
                far ? 10 : 32, far ? 4 : 9, t -> .003 + .047 * Math.sin(t * Math.PI), 4, 7);
        gem(b, p(.09, -.62, -.11), p(.09, -.79, -.11), .053, far ? 3 : 8, 7);
    }

    static void sprout(Builder b, boolean far) {
        var node = p(.02, -.7, 0);
        pipe(b, t -> p(.02 * t, -.48 - .22 * t, .04 * Math.sin(Math.PI * t)), far ? 3 : 10, far ? 4 : 9, .022, 1);
        for (int side : new int[]{-1, 1}) {
            var tip = p(.29 * side, -.84 + side * .045, .12 * side);
            feather(b, node, tip, .09, .045, far ? 4 : 14, far ? 4 : 9, side > 0 ? 6 : 4);
        }
    }
}
