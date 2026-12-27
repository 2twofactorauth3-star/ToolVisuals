package ru.he3hauka.toolvisuals.client.optimization.frame;

import net.minecraft.client.Minecraft;
import net.minecraft.tags.FluidTags;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.OPT_SMART_LIQUIDS;

public final class FluidActivity {
    public interface Sprite {
        void toolvisuals$fluid(int kind);
    }

    private static volatile int distant;
    private static Object world;
    private static int delay;

    public static int kind(String path) {
        return switch (path) {
            case "block/water_still", "block/water_flow", "block/water_overlay" -> 1;
            case "block/lava_still", "block/lava_flow" -> 2;
            default -> 0;
        };
    }

    public static boolean slow(int kind) {
        return (distant & kind) != 0 && FramePolicy.enabled(OPT_SMART_LIQUIDS) && !ReplayScope.active();
    }

    static void tick(Minecraft client) {
        if (world != client.level || client.player == null || !FramePolicy.enabled(OPT_SMART_LIQUIDS)
                || ReplayScope.active()) {
            world = client.level;
            distant = delay = 0;
            return;
        }
        if (world == null || delay-- > 0) return;
        delay = 9;
        var camera = client.getCameraEntity();
        if (camera == null) {
            distant = 0;
            return;
        }
        var pos = camera.blockPosition();
        int flags = 3;
        for (int x = (pos.getX() - 12) >> 4; x <= (pos.getX() + 12) >> 4 && flags != 0; x++) {
            for (int z = (pos.getZ() - 12) >> 4; z <= (pos.getZ() + 12) >> 4 && flags != 0; z++) {
                var chunk = client.level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    distant = 0;
                    return;
                }
                var sections = chunk.getSections();
                int first = Math.max(0, chunk.getSectionIndex(pos.getY() - 12));
                int end = Math.min(sections.length - 1, chunk.getSectionIndex(pos.getY() + 12));
                for (int y = first; y <= end && flags != 0; y++) {
                    var section = sections[y];
                    if (section.hasOnlyAir()) continue;
                    if ((flags & 1) != 0 && section.maybeHas(s -> s.getFluidState().is(FluidTags.WATER))) flags &= ~1;
                    if ((flags & 2) != 0 && section.maybeHas(s -> s.getFluidState().is(FluidTags.LAVA))) flags &= ~2;
                }
            }
        }
        distant = flags;
    }
}
