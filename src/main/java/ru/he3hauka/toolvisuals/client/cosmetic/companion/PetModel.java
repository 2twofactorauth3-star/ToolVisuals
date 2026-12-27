package ru.he3hauka.toolvisuals.client.cosmetic.companion;

import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;

record PetModel(CompanionScene pet, Vec3 root, Vec3 right, Vec3 front, VertexSink out) {
    private static final int CREAM = 0xfff0cc;
    private static final int INK = 0x222033;

    static void render(CompanionScene scene, Vec3 origin, VertexSink sink) {
        double yaw = scene.yaw();
        var model = new PetModel(scene, origin, new Vec3(Math.cos(yaw), 0, -Math.sin(yaw)),
                new Vec3(Math.sin(yaw), 0, Math.cos(yaw)), sink);
        switch (scene.pet()) {
            case 1 -> model.dragon();
            case 2, 6 -> model.paws(scene.pet() == 6);
            case 3 -> model.ghost();
            case 4 -> model.robot();
            case 5 -> model.bee();
        }
    }

    private void eyes(double y, double z, int color) {
        double blink = pet.time() % 3.8 < .12 ? .009 : .046;
        for (int s : new int[]{-1, 1}) box(s * .063, y, z, .028, blink, .014, color);
    }

    private void paws(boolean fox) {
        double pace = pet.pace();
        double wag = Math.sin(pet.time() * (fox ? 6 : 2.4));
        int coat = fox ? 0xe78a3e : pet.coat();
        box(0, 0, 0, .234, .19, .37, coat);
        box(0, .123, .16, .26, .225, .22, coat);
        for (int s : new int[]{-1, 1}) {
            box(s * .089, .26, .14, .072, .102, .065, fox ? INK : coat);
            box(s * .089, .258, .175, .038, .057, .008, fox ? pet.coat() : 0xf19aac);
            for (int leg : new int[]{-1, 1}) {
                double step = s * leg * pace * Math.sin(12 * pet.time());
                box(s * .071, -.132 + .04 * Math.max(0, step), leg * .122 + .065 * step, .064, .14, .073, coat);
            }
        }
        box(0, .076, .274, .131, .068, .059, CREAM);
        box(0, .108, .309, .037, .025, .019, INK);
        eyes(.147, .273, INK);
        for (int i = 0; i < 6; i++) {
            double w = fox ? .09 + .055 * Math.sin(i * .6) : .049;
            box(.027 * i * wag, .035 + i * .042, -.18 - i * .034, w, w + .036, w, i > 3 ? CREAM : coat);
        }
    }

    private void dragon() {
        double flap = Math.sin(pet.time() * 8);
        box(0, 0, 0, .22, .21, .45, pet.coat());
        box(0, .092, .21, .274, .229, .23, pet.coat());
        box(0, .05, .345, .20, .09, .11, 0x63577f);
        eyes(.121, .33, 0xffca55);
        for (int s : new int[]{-1, 1}) {
            box(s * .091, .224, .123, .048, .11, .047, CREAM);
            for (int i = 0; i < 6; i++) {
                double y = .095 + .036 * i * flap;
                box(s * (.12 + i * .059), y, -.022, .067, .055, .32 - .036 * i, pet.coat());
                box(s * (.12 + i * .059), y + .02, .129 - .018 * i, .068, .037, .037, INK);
            }
        }
        for (int i = 0; i < 7; i++) {
            double w = .117 - .01 * i;
            box(.015 * i * Math.sin(pet.time() * 3 - i * .4), -.016 * i, -.22 - .055 * i, w, w, .083, pet.coat());
        }
    }

    private void ghost() {
        box(0, .035, 0, .314, .29, .263, pet.coat());
        box(0, .185, 0, .229, .052, .197, pet.coat());
        eyes(.075, .138, INK);
        box(0, .008, .138, .046, .035, .012, INK);
        for (int i = -2; i <= 2; i++) {
            double h = .118 + .05 * Math.sin(4 * pet.time() + i);
            box(.062 * i, -.089 - h / 2, 0, .061, h, .23, pet.coat());
        }
    }

    private void robot() {
        double scan = Math.sin(pet.time() * 2.3);
        box(0, .05, 0, .32, .233, .24, 0xe7eeff);
        box(0, .058, .123, .274, .13, .021, INK);
        box(.072 * scan, .06, .14, .099, .035, .016, pet.coat());
        box(0, -.107, 0, .171, .119, .173, INK);
        box(0, .206, 0, .024, .093, .022, INK);
        box(0, .25, 0, .052, .05, .05, pet.coat());
        for (int s : new int[]{-1, 1}) {
            box(s * .169, -.07 + .041 * scan * s, 0, .082, .132, .122, pet.coat());
        }
    }

    private void bee() {
        for (int i = 0; i < 5; i++)
            box(0, 0, .14 - .07 * i, .233, .219, .071, i % 2 == 0 ? 0xffbc47 : 0x513524);
        eyes(.021, .18, INK);
        for (int s : new int[]{-1, 1}) {
            box(s * .147, .14 + .058 * Math.sin(26 * pet.time()), 0, .21, .03, .14, pet.coat());
            box(s * .071, .127, .149, .024, .088, .027, INK);
        }
    }

    private void box(double x, double y, double z, double w, double h, double d, int rgb) {
        double s = pet.scale();
        var p = root.add(right.scale(x * s)).add(0, y * s, 0).add(front.scale(z * s));
        Vec3 a = right.scale(w * .5 * s);
        Vec3 b = new Vec3(0, h * .5 * s, 0);
        Vec3 c = front.scale(d * .5 * s);
        face(p.add(b), a, c, rgb, 1);
        face(p.subtract(b), a, c, rgb, .57);
        face(p.add(a), b, c, rgb, .83);
        face(p.subtract(a), b, c, rgb, .77);
        face(p.add(c), a, b, rgb, .95);
        face(p.subtract(c), a, b, rgb, .72);
    }

    private void face(Vec3 p, Vec3 a, Vec3 b, int rgb, double light) {
        int c = 0xff000000 | (int)((rgb >> 16 & 255) * light) << 16
                | (int)((rgb >> 8 & 255) * light) << 8 | (int)((rgb & 255) * light);
        vertex(p.add(a).add(b), c);
        vertex(p.add(a).subtract(b), c);
        vertex(p.subtract(a).subtract(b), c);
        vertex(p.subtract(a).add(b), c);
    }

    private void vertex(Vec3 p, int color) {
        out.vertex((float)p.x, (float)p.y, (float)p.z, color);
    }
}
