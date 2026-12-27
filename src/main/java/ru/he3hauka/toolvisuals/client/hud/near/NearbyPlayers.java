package ru.he3hauka.toolvisuals.client.hud.near;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import ru.he3hauka.toolvisuals.client.optimization.hud.PlayerRoster;

final class NearbyPlayers {
    private final int limit;
    private static final Comparator<Entry> ORDER = Comparator.comparingDouble(Entry::distance)
            .thenComparing(Entry::name);

    record Entry(String name, double distance, double dx, double dy, double dz, double oldX, double oldZ) {
        Entry(String name, double distance, double dx, double dy, double dz) {
            this(name, distance, dx, dy, dz, dx, dz);
        }

        double x(float partial) {
            return oldX + (dx - oldX) * partial;
        }

        double z(float partial) {
            return oldZ + (dz - oldZ) * partial;
        }

        float rotation(float yaw) {
            return (float)(Math.atan2(-dx, dz) - Math.toRadians(yaw) - Math.PI / 2);
        }

        boolean vertical() {
            return dx * dx + dz * dz < .01;
        }

        String elevation() {
            long change = Math.round(dy);
            return change == 0 ? "" : (change > 0 ? "+" : "") + change;
        }
    }

    final List<Entry> rows = new ArrayList<>();
    private final int radius;
    private int count;

    NearbyPlayers(int radius) {
        this(radius, 8);
    }

    NearbyPlayers(int radius, int limit) {
        this.limit = limit;
        this.radius = radius;
    }

    int count() {
        return count;
    }

    void add(String name, double dx, double dy, double dz) {
        add(name, dx, dy, dz, dx, dz);
    }

    void add(String name, double dx, double dy, double dz, double oldX, double oldZ) {
        double squared = dx * dx + dy * dy + dz * dz;
        if (!Double.isFinite(squared) || squared > radius * radius) return;
        count++;
        double distance = Math.sqrt(squared);
        if (rows.size() == limit && distance > rows.getLast().distance) return;
        boolean jump = Math.hypot(dx - oldX, dz - oldZ) > 8;
        var entry = new Entry(name, distance, dx, dy, dz, jump ? dx : oldX, jump ? dz : oldZ);
        int index = 0;
        while (index < rows.size() && ORDER.compare(rows.get(index), entry) <= 0) index++;
        if (index == limit) return;
        rows.add(index, entry);
        if (rows.size() > limit) rows.removeLast();
    }

    static NearbyPlayers collect(Minecraft client, int radius, int limit) {
        var result = new NearbyPlayers(radius, limit);
        var self = client.player;
        if (self == null || client.level == null) return result;
        var listed = PlayerRoster.listedOnline(client);
        for (var player : client.level.players()) {
            if (player == self || player.isSpectator() || !player.isAlive() || player.isInvisibleTo(self)) continue;
            String name = listed.get(player.getUUID());
            if (name == null || ru.he3hauka.toolvisuals.client.render.filter.NoRender.hidesEntity(player)) continue;
            result.add(name, player.getX() - self.getX(), player.getY() - self.getY(), player.getZ() - self.getZ(),
                    player.xo - self.xo, player.zo - self.zo);
        }
        return result;
    }

    static NearbyPlayers sample(int radius) {
        var result = new NearbyPlayers(radius);
        result.add("Alex", 0, 0, 4);
        result.add("Steve", -7, 3, 5);
        result.add("PlayerOne", 9, -4, -8);
        return result;
    }
}
