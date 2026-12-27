package ru.he3hauka.toolvisuals.client.cosmetic.accessory.render;

import ru.he3hauka.toolvisuals.cosmetic.accessory.AccessoryLook;

final class HologramLight {
    static int[] paints(AccessoryLook look, float phase, double time) {
        int[] paints = new int[256];
        for (int i = 0; i < 8; i++) {
            double band = .5 + .5 * Math.cos(phase - i * Math.PI / 4);
            var base = look.backColors().sample(time, i / 7d);
            for (int shade = 0; shade < 32; shade++) {
                int rgb = 0xff000000;
                double pulse = .38 + .29 * band + .33 * shade / 31;
                for (int shift = 0; shift <= 16; shift += 8) {
                    int c = base >> shift & 255;
                    rgb |= Math.min(255, (int)(pulse * c + 84 * Math.pow(band, 4))) << shift;
                }
                paints[i * 32 + shade] = rgb;
            }
        }
        return paints;
    }
}
