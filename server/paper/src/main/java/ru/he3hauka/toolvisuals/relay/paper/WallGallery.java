package ru.he3hauka.toolvisuals.relay.paper;

import java.util.*;
import ru.he3hauka.toolvisuals.network.graffiti.GraffitiWire.*;

import static ru.he3hauka.toolvisuals.network.graffiti.GraffitiWire.*;

final class WallGallery {
    private record Key(UUID world, Face face) {}
    private record Work(UUID artist, Mark mark) {}

    private final Map<Key, Work> walls = new LinkedHashMap<>();

    synchronized boolean edit(UUID world, UUID artist, Face face, Drawing drawing, boolean moderator) {
        var key = new Key(world, face);
        var old = walls.get(key);
        if (old != null && !old.artist.equals(artist) && !(moderator && drawing == null)) return false;
        if (drawing == null) return walls.remove(key) != null;
        if (drawing.empty()) return false;
        if (old == null && (walls.size() >= 512 ||
                walls.values().stream().filter(w -> w.artist.equals(artist)).limit(8).count() >= 8)) return false;
        walls.put(key, new Work(artist, new Mark(face, drawing)));
        return true;
    }

    synchronized void remove(UUID world, int x, int y, int z) {
        for (int side = 0; side < 6; side++) walls.remove(new Key(world, new Face(x, y, z, side)));
    }

    synchronized List<Mark> nearby(UUID world, double x, double y, double z) {
        return walls.entrySet().stream()
                .filter(entry -> entry.getKey().world.equals(world))
                .map(entry -> entry.getValue().mark)
                .filter(mark -> mark.face().distance(x, y, z) <= RANGE * RANGE)
                .sorted(Comparator.comparingDouble(mark -> mark.face().distance(x, y, z)))
                .limit(MAX).toList();
    }
}
