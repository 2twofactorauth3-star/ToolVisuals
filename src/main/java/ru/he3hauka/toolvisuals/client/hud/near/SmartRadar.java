package ru.he3hauka.toolvisuals.client.hud.near;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import ru.he3hauka.toolvisuals.client.optimization.Optimizations;
import ru.he3hauka.toolvisuals.client.optimization.hud.PlayerRoster;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.OPT_SMART_RADAR;

public final class SmartRadar {
    private static final SmartRadar CACHE = new SmartRadar();
    private Object owner;
    private NearbyPlayers snapshot;
    private int range;
    private int capacity;
    private long revision;

    public static void beginTick() {
        CACHE.owner = null;
        CACHE.snapshot = null;
    }

    static NearbyPlayers nearby(Minecraft client, int radius, int limit) {
        if (!Optimizations.enabled(OPT_SMART_RADAR)) return NearbyPlayers.collect(client, radius, limit);
        return CACHE.get(client.player, PlayerRoster.presentation(), radius, limit,
                () -> NearbyPlayers.collect(client, radius, limit));
    }

    NearbyPlayers get(Object player, long roster, int radius, int limit, Supplier<NearbyPlayers> collect) {
        if (snapshot == null || player != owner || revision != roster || range != radius || capacity != limit) {
            snapshot = collect.get();
            owner = player;
            revision = roster;
            range = radius;
            capacity = limit;
        }
        return snapshot;
    }
}
