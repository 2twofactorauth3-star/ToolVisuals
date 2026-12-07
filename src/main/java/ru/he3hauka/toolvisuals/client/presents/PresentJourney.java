package ru.he3hauka.toolvisuals.client.presents;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import ru.he3hauka.toolvisuals.network.world.WorldContextWire.Area;

public final class PresentJourney {
    public static final String ARENA_COMMAND = "warp pvp";
    private Object connection;
    private String context = "";
    private final EnumSet<PresentCatalog> sent = EnumSet.noneOf(PresentCatalog.class);

    public void scope(Object connection, String context) {
        Objects.requireNonNull(context);
        if (context.isEmpty() && connection != null && this.connection == connection) return;
        if (this.connection != connection || !this.context.equals(context)) {
            this.connection = connection;
            this.context = context;
            sent.clear();
        }
    }

    public boolean travel(PresentCatalog catalog, Area area, Set<Integer> collected, BooleanSupplier send) {
        if (context.isEmpty() || connection == null || sent.contains(catalog) || area != Area.SPAWN
                || catalog.arena.stream().allMatch(point -> collected.contains(point.id()))
                || !catalog.spawnComplete(collected)) return false;
        if (!send.getAsBoolean()) return false;
        sent.add(catalog);
        return true;
    }

    public void reset(PresentCatalog catalog) {
        sent.remove(catalog);
    }
}
