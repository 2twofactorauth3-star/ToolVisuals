package ru.he3hauka.toolvisuals.client.presents;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import ru.he3hauka.toolvisuals.network.world.WorldContextWire.Area;

public enum PresentCatalog {
    GRIEF_1("grief1-newyear-2026-12", List.of(
            new Present(1, -9, 73, 17),
            new Present(2, 0, 70, -8),
            new Present(3, -10, 67, -16),
            new Present(4, 30, 64, -38),
            new Present(5, -12, 70, 12),
            new Present(6, -41, 67, 16),
            new Present(7, -73, 67, 21),
            new Present(8, 1, 58, 35),
            new Present(9, -15, 50, 42),
            new Present(10, -30, 64, -40),
            new Present(11, -33, 67, -63),
            new Present(12, -16, 78, -91),
            new Present(13, 2, 74, -101),
            new Present(14, 15, 74, -86),
            new Present(15, 44, 72, -89),
            new Present(16, 97, 68, -70),
            new Present(17, 124, 64, -39),
            new Present(18, 111, 75, -10),
            new Present(19, 100, 92, 8),
            new Present(20, 93, 85, 20),
            new Present(21, 67, 97, 48),
            new Present(22, 46, 105, 37),
            new Present(23, 1, 101, 65),
            new Present(24, -21, 102, 55),
            new Present(25, -42, 85, -14),
            new Present(26, -67, 86, -28),
            new Present(27, -67, 74, -52),
            new Present(28, -75, 73, -66),
            new Present(29, -61, 71, -88)), List.of(new Present(30, -156, 13, -303))),
    GRIEF_2("halloween-2026-11", List.of(
            new Present(1, -9, 73, 17),
            new Present(2, -35, 69, -2),
            new Present(4, -17, 70, 32),
            new Present(5, 15, 64, 38),
            new Present(6, 44, 58, 104),
            new Present(7, 5, 45, 125),
            new Present(8, -7, 52, 178),
            new Present(9, -56, 52, 162),
            new Present(10, -77, 53, 136),
            new Present(11, -96, 70, 124),
            new Present(12, -134, 60, 97),
            new Present(13, -162, 67, 89),
            new Present(14, -192, 66, 95),
            new Present(15, -197, 67, 117),
            new Present(16, -215, 68, 97),
            new Present(17, -226, 80, 90),
            new Present(18, -245, 95, 86),
            new Present(19, -230, 105, 58),
            new Present(20, -244, 121, 50),
            new Present(21, -247, 120, 21),
            new Present(22, -222, 124, -8),
            new Present(23, -206, 97, -33),
            new Present(24, -193, 94, -36),
            new Present(25, -181, 91, -33),
            new Present(26, -189, 93, -38),
            new Present(27, -186, 103, -36),
            new Present(28, -186, 108, -45),
            new Present(29, -170, 93, -22),
            new Present(30, -163, 92, -3)), List.of(new Present(3, -156, 13, -303)));

    public final String id;
    public final List<Present> spawn, arena, all;
    public final Set<Integer> ids;

    PresentCatalog(String id, List<Present> spawn, List<Present> arena) {
        this.id = id;
        this.spawn = spawn;
        this.arena = arena;
        this.all = Stream.concat(spawn.stream(), arena.stream()).toList();
        this.ids = all.stream().map(Present::id).collect(Collectors.toUnmodifiableSet());
    }

    public static PresentCatalog selected(int choice) {
        return switch (choice) {
            case 1 -> GRIEF_1;
            case 2 -> GRIEF_2;
            default -> null;
        };
    }

    public static Area area(String dimension) {
        if (dimension == null) return Area.OTHER;
        int separator = dimension.indexOf(':');
        return separator > 0 ? Area.fromName(dimension.substring(separator + 1)) : Area.OTHER;
    }

    public List<Present> points(Area area) {
        return switch (area) {
            case SPAWN -> spawn;
            case ARENA -> arena;
            case OTHER -> List.of();
        };
    }

    public boolean spawnComplete(Set<Integer> collected) {
        return spawn.stream().allMatch(point -> collected.contains(point.id()));
    }

    public List<Present> remaining(Area area, Set<Integer> collected) {
        if (area == Area.ARENA && !spawnComplete(collected)) return List.of();
        return points(area).stream().filter(point -> !collected.contains(point.id())).toList();
    }

    public Present at(Area area, int x, int y, int z) {
        for (var point : points(area)) if (point.matches(x, y, z)) return point;
        return null;
    }
}
