package ru.he3hauka.toolvisuals.client.effects;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry.VertexSink;

import static ru.he3hauka.toolvisuals.client.effects.FxMesh.fade;

record StrikeAsh(List<Patch> patches) {
    record Patch(double x, double y, double z, double distance, double density, int rgb, int seed) {}
    private static final int GRID = 4;
    private static final double STEP = 1.0 / GRID;

    static StrikeAsh capture(ClientLevel level, Vec3 center) {
        var result = new ArrayList<Patch>();
        int base = (int)Math.floor(center.y);
        double[] heights = new double[GRID * GRID];
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int x = (int)Math.floor(center.x) + dx;
                int z = (int)Math.floor(center.z) + dz;
                if (Math.hypot(x + .5 - center.x, z + .5 - center.z) > 4.5) continue;
                Arrays.fill(heights, Double.NEGATIVE_INFINITY);
                for (int y = base + 1; y >= base - 4; y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    var state = level.getBlockState(pos);
                    if (state.isAir()) continue;
                    if (!state.getFluidState().isEmpty()) break;
                    for (var box : state.getCollisionShape(level, pos).toAabbs()) {
                        cover(heights, box, y - center.y);
                    }
                }
                scatter(result, heights, x - center.x, z - center.z);
            }
        }
        return new StrikeAsh(List.copyOf(result));
    }

    static void cover(double[] heights, AABB box, double y) {
        for (int i = 0; i < heights.length; i++) {
            double x = i % GRID * STEP;
            double z = i / GRID * STEP;
            if (x >= box.minX && x + STEP <= box.maxX && z >= box.minZ && z + STEP <= box.maxZ)
                heights[i] = Math.max(heights[i], y + box.maxY);
        }
    }

    static void scatter(List<Patch> result, double[] heights, double x, double z) {
        for (int i = 0; i < heights.length; i++) {
            double y = heights[i];
            if (y < -3.2 || y > .48) continue;
            double px = x + (i % GRID + .5) * STEP;
            double pz = z + (i / GRID + .5) * STEP;
            double r = Math.hypot(px, pz);
            double grain = Math.sin(px * 127.1 + pz * 311.7) * 43758.5453;
            int seed = (int)((grain - Math.floor(grain)) * Integer.MAX_VALUE);
            double angle = Math.atan2(pz, px);
            double edge = 3.13 + .33 * Math.sin(7 * angle) + .21 * Math.cos(13 * angle);
            double density = Math.clamp((edge - r) * .81 + (seed & 255) * .0024 - .24, 0, 1);
            if (density < .055) continue;
            int value = 25 + (seed >>> 9 & 15) + (int)(r * 9 + 6 * Math.sin(4 * angle + r * 2));
            int rgb = value * 0x010101 + 0x050300;
            result.add(new Patch(px, y + .009, pz, r, density, rgb, seed));
        }
    }

    void draw(VertexSink sink, Vec3 center, double age, boolean crowded) {
        double opacity = Math.clamp((100 - age) / 14, 0, 1);
        for (var p : patches) {
            double spread = Math.clamp(1.3 + age * .62 - p.distance, 0, 1);
            double alpha = spread * opacity * p.density;
            if (alpha < .005) continue;
            double x = center.x + p.x;
            double y = center.y + p.y;
            double z = center.z + p.z;
            tile(sink, x, y, z, .125, .125, fade(p.rgb, alpha * .94));
            if ((p.seed >>> 24 & (crowded ? 7 : 1)) != 0) continue;
            double dx = (p.seed >>> 16 & 15) * .009 - .0675;
            double dz = (p.seed >>> 20 & 15) * .009 - .0675;
            double heat = Math.max(0, 1 - age / (37 + (p.seed & 31)));
            boolean hot = (p.seed & 7) == 1 && heat > .06;
            int color = hot ? 0xff7627 : (p.seed & 1) == 0 ? 0x171616 : 0xb9b4a7;
            tile(sink, x + dx, y + .005, z + dz, .025 + (p.seed & 7) * .004, .022,
                    fade(color, alpha * (hot ? heat : .33)));
        }
    }

    private static void tile(VertexSink sink, double x, double y, double z, double w, double h, int color) {
        sink.vertex((float)(x - w), (float)y, (float)(z - h), color);
        sink.vertex((float)(x - w), (float)y, (float)(z + h), color);
        sink.vertex((float)(x + w), (float)y, (float)(z + h), color);
        sink.vertex((float)(x + w), (float)y, (float)(z - h), color);
    }
}
