package ru.he3hauka.toolvisuals.client.presents;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ru.he3hauka.toolvisuals.client.storage.JsonFile;

public final class PresentProgress {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Set<Integer> HISTORICAL_IDS = PresentCatalog.GRIEF_2.ids;
    private static final String PREVIOUS_GRIEF_ONE = "grief1-2026-12";
    // Index old ID minus one, value the new ID for the same block.
    private static final List<Integer> GRIEF_ONE_RENUMBERED = List.of(
            28, 7, 27, 26, 29, 25, 6, 11, 10, 24, 12, 9, 5, 3, 1,
            2, 8, 23, 13, 14, 4, 15, 22, 21, 20, 16, 19, 18, 17);
    private static final Set<Integer> PREVIOUS_GRIEF_ONE_IDS = Set.copyOf(GRIEF_ONE_RENUMBERED);
    private final JsonFile file;
    private Map<String, Map<String, Set<Integer>>> catalogs = Map.of();

    public PresentProgress(Path path) { file = new JsonFile(path, 256 * 1024); }

    public void load() throws IOException {
        var loaded = file.read(json -> {
            var saved = GSON.fromJson(json, Saved.class);
            if (saved == null) throw new IOException("Invalid present progress");
            if (saved.version == 1 || saved.version == 2)
                return Map.of("legacy-2026-10", validateServers(saved.servers, HISTORICAL_IDS));
            if (saved.version != 3 || saved.catalogs == null || saved.catalogs.size() > 8)
                throw new IOException("Invalid present catalogs");
            var next = new HashMap<String, Map<String, Set<Integer>>>();
            for (var entry : saved.catalogs.entrySet()) {
                if (entry.getKey() == null || !entry.getKey().matches("[a-z0-9][a-z0-9_.-]{0,63}"))
                    throw new IOException("Invalid present catalog");
                next.put(entry.getKey(), validateServers(entry.getValue(), idsFor(entry.getKey())));
            }
            migrateGriefOne(next);
            return Map.copyOf(next);
        });
        if (loaded != null) catalogs = loaded;
    }

    private static Set<Integer> idsFor(String id) {
        if (PREVIOUS_GRIEF_ONE.equals(id)) return PREVIOUS_GRIEF_ONE_IDS;
        for (var catalog : PresentCatalog.values()) if (catalog.id.equals(id)) return catalog.ids;
        return HISTORICAL_IDS;
    }

    private static void migrateGriefOne(Map<String, Map<String, Set<Integer>>> catalogs) {
        var previous = catalogs.remove(PREVIOUS_GRIEF_ONE);
        String catalog = PresentCatalog.GRIEF_1.id;
        if (previous == null || catalogs.containsKey(catalog)) return;
        var migrated = new HashMap<String, Set<Integer>>();
        for (var entry : previous.entrySet()) {
            var ids = new HashSet<Integer>();
            for (int id : entry.getValue()) ids.add(GRIEF_ONE_RENUMBERED.get(id - 1));
            migrated.put(entry.getKey(), Set.copyOf(ids));
        }
        catalogs.put(catalog, Map.copyOf(migrated));
    }

    private static Map<String, Set<Integer>> validateServers(Map<String, Set<Integer>> servers, Set<Integer> ids) throws IOException {
        if (servers == null || servers.size() > 128) throw new IOException("Invalid present progress");
        var next = new HashMap<String, Set<Integer>>();
        for (var entry : servers.entrySet()) {
            validate(entry.getKey());
            if (entry.getValue() == null || entry.getValue().size() > ids.size() || !ids.containsAll(entry.getValue()))
                throw new IOException("Invalid collected presents");
            next.put(entry.getKey(), Set.copyOf(entry.getValue()));
        }
        return Map.copyOf(next);
    }

    private Map<String, Set<Integer>> current(PresentCatalog catalog) { return catalogs.getOrDefault(catalog.id, Map.of()); }
    public Set<Integer> collected(PresentCatalog catalog, String server) { return current(catalog).getOrDefault(server, Set.of()); }

    public boolean collect(PresentCatalog catalog, String server, Present present) throws IOException {
        validate(server);
        if (!catalog.all.contains(present)) throw new IllegalArgumentException("Unknown present");
        var points = new HashSet<>(collected(catalog, server));
        if (!points.add(present.id())) return false;
        var next = new HashMap<>(current(catalog));
        next.put(server, Set.copyOf(points));
        write(catalog, next);
        return true;
    }

    public void reset(PresentCatalog catalog, String server) throws IOException {
        validate(server);
        var next = new HashMap<>(current(catalog)); next.remove(server); write(catalog, next);
    }

    private void write(PresentCatalog catalog, Map<String, Set<Integer>> next) throws IOException {
        if (next.size() > 128) throw new IOException("Present progress server limit reached");
        var updated = new HashMap<>(catalogs);
        updated.put(catalog.id, Map.copyOf(next));
        if (updated.size() > 8) throw new IOException("Present catalog limit reached");
        var saved = new Saved(); saved.version = 3; saved.catalogs = updated;
        file.write(GSON.toJson(saved));
        catalogs = Map.copyOf(updated);
    }

    private static void validate(String server) {
        if (server == null || server.isBlank() || server.length() > 2048 || server.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Invalid present progress context");
    }

    private static final class Saved {
        int version;
        Map<String, Set<Integer>> servers;
        Map<String, Map<String, Set<Integer>>> catalogs;
    }
}
