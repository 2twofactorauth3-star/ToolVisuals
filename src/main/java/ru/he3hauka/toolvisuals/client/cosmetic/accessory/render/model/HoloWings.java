package ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.model;

import ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.AccessoryMesh;
import static ru.he3hauka.toolvisuals.client.cosmetic.accessory.render.model.MeshPrimitives.*;

final class HoloWings {
    static int build(AccessoryMesh.Builder mesh, boolean far) {
        WingModels.attachment(mesh, far, 3);
        pipe(mesh, t -> p(.04 + .45 * t, .13 - .45 * t, .16 + .05 * t), far ? 2 : 6, far ? 3 : 6, .032, 2);
        gem(mesh, p(.3, -.14, .21), p(.51, -.35, .22), .076, far ? 4 : 8, 7);
        int split = mesh.mark();
        int bands = far ? 6 : 14;
        for (int i = 0; i < bands; i++) {
            double f = i / (bands - 1d);
            double distance = 1.18 - .66 * f + .07 * Math.cos(f * 14);
            Curve arc = t -> p(.44 + distance * t, -.31 + f * .25 + (1.42 * f - .72) * t
                    + .18 * Math.sin(Math.PI * t), .19 + .27 * t * t + .12 * f);
            tube(mesh, arc, far ? 4 : 12, far ? 3 : 6, t -> .004 + .014 * Math.sin(Math.PI * t),
                    i % 8, (i + 3) % 8);
            if (!far) gem(mesh, arc.at(.948), arc.at(1), .021, 5, i % 8);
        }
        return split;
    }
}
