package ru.he3hauka.toolvisuals.client.effects;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class BetterRain {
    public record Drop(Vec3 point, long tick, boolean water, boolean splash, boolean ripple) {}
    private static final List<Drop> DROPS = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static Object world;

    public static List<Drop> snapshot() {
        return List.copyOf(DROPS);
    }

    static void tick(Minecraft client) {
        var level = client.level;
        var config = ToolVisualsClient.CONFIG;
        if (level != world) {
            DROPS.clear();
            world = level;
        }
        if (level == null || client.player == null || !config.active(BETTER_RAIN) || ReplayScope.active()
                || config.active(WORLD_CUSTOMIZER) && config.flag(CLEAR_WEATHER)
                || NoRender.hides(RenderOption.RAIN) || !level.isRaining()) {
            DROPS.clear();
            return;
        }
        if (client.isPaused()) return;
        long tick = level.getGameTime();
        DROPS.removeIf(drop -> tick - drop.tick >= 13 || tick < drop.tick);
        boolean splash = config.flag(RAIN_SPLASH) && !NoRender.hides(RenderOption.ALL_PARTICLES);
        int density = (int)Math.ceil(level.getRainLevel(1) * config.number(RAIN_DENSITY));
        density = ru.he3hauka.toolvisuals.client.optimization.frame.FramePolicy.weather(density);
        for (int i = 0; i < density && DROPS.size() < 128; i++) {
            double x = client.player.getX() + (RANDOM.nextDouble() - .5) * 18;
            double z = client.player.getZ() + (RANDOM.nextDouble() - .5) * 18;
            var column = BlockPos.containing(x, client.player.getY(), z);
            if (!level.hasChunkAt(column)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
            if (Math.abs(y - client.player.getY()) > 7) continue;
            var above = new BlockPos(column.getX(), y, column.getZ());
            if (!level.isRainingAt(above)) continue;
            var floor = above.below();
            var state = level.getBlockState(floor);
            var liquid = state.getFluidState();
            boolean water = liquid.is(FluidTags.WATER) && state.getCollisionShape(level, floor).isEmpty();
            if (!water && !state.isFaceSturdy(level, floor, Direction.UP)) continue;
            double surface = water ? floor.getY() + liquid.getHeight(level, floor) : y;
            DROPS.add(new Drop(new Vec3(x, surface + .015, z), tick, water, splash, water && config.flag(RAIN_RIPPLES)));
        }
    }

    public static void emit(List<Drop> drops, EffectGeometry.Frame frame, EffectGeometry.VertexSink sink) {
        for (var drop : drops) {
            double age = frame.time() - drop.tick;
            Vec3 p = drop.point.subtract(frame.camera());
            if (age < 0 || age > 13) continue;
            if (age < 4) {
                Vec3 end = p.add(0, (4 - age) * 1.15, 0);
                FxMesh.line(sink, end, end.add(0, .52, 0), frame.right().scale(.012), 0x889ccfff);
                continue;
            }
            double t = (age - 4) / 9;
            if (drop.ripple) {
                FxMesh.ring(sink, p, .04 + .36 * t, .018, FxMesh.fade(0xa6eaff, .72 * (1 - t)), 16);
            }
            if (!drop.splash || t > .55) continue;
            for (int i = 0; i < 3; i++) {
                double angle = i * Math.TAU / 3 + drop.point.x;
                double u = t / .55;
                Vec3 pos = p.add(Math.cos(angle) * .22 * u, .62 * u * (1 - u), Math.sin(angle) * .22 * u);
                FxMesh.spark(sink, frame, pos, .026, FxMesh.fade(0xc9eaff, 1 - u));
            }
        }
    }
}
