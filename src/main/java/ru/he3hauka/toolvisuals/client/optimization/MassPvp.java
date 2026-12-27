package ru.he3hauka.toolvisuals.client.optimization;

import net.minecraft.client.Minecraft;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.optimization.hud.PlayerRoster;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class MassPvp {
    private static Object world;
    private static int hold;
    private static int delay;
    private static boolean crowded;

    public static boolean active() {
        return crowded && Optimizations.enabled(OPT_MASS_PVP) && !ReplayScope.active();
    }

    static boolean enough(int players, int threshold, boolean active) {
        return players >= threshold - (active ? 2 : 0);
    }

    public static void tick(Minecraft client) {
        if (world != client.level || client.player == null || !Optimizations.enabled(OPT_MASS_PVP)
                || ReplayScope.active()) {
            crowded = false;
            hold = delay = 0;
            world = client.level;
            return;
        }
        if (world == null || client.isPaused() || delay-- > 0) return;
        delay = 4;
        int threshold = (int)ToolVisualsClient.CONFIG.value(OPT_MASS_THRESHOLD);
        int count = 0;
        if (client.level.players().size() > threshold - 2) {
            var listed = PlayerRoster.listedOnline(client);
            for (var player : client.level.players()) {
                if (player == client.player || player.isSpectator() || !player.isAlive()
                        || player.distanceToSqr(client.player) > 32 * 32 || !listed.containsKey(player.getUUID())
                        || player.isInvisibleTo(client.player) || NoRender.hidesEntity(player)) continue;
                if (++count >= threshold) break;
            }
        }
        if (enough(count, threshold, crowded)) {
            crowded = true;
            hold = 8;
        } else if (crowded && --hold <= 0) crowded = false;
    }
}
