package ru.he3hauka.toolvisuals.client.talisman;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class RunePalette {
    public static final int LIMIT = 32;
    static final String DEFAULT = "ToolRise";
    static final String RESOURCE = "/assets/toolvisuals/talismans/ToolRise.json";
    public final String name;
    public final Map<String, Shade> entries;

    public static final class Shade {
        public final int slot;
        public final int rgb;

        Shade(int slot, int rgb) {
            this.slot = slot;
            this.rgb = rgb;
        }
    }

    private RunePalette(String name, Map<String, Shade> entries) {
        this.name = name;
        this.entries = Map.copyOf(entries);
    }

    static RunePalette bundled() throws IOException {
        try (var input = RunePalette.class.getResourceAsStream(RESOURCE)) {
            if (input == null) throw new FileNotFoundException(RESOURCE);
            return parse(DEFAULT, new InputStreamReader(input, StandardCharsets.UTF_8));
        }
    }

    static RunePalette initialize(Path folder) throws IOException {
        Files.createDirectories(folder);
        var target = folder.resolve(DEFAULT + ".json");
        if (Files.notExists(target)) {
            try (var input = RunePalette.class.getResourceAsStream(RESOURCE)) {
                if (input == null) throw new FileNotFoundException(RESOURCE);
                Files.copy(input, target);
            }
        }
        var selection = folder.resolve("active.txt");
        return load(folder, Files.isRegularFile(selection) && Files.size(selection) <= 128
                ? Files.readString(selection).strip() : DEFAULT);
    }

    static RunePalette load(Path folder, String name) throws IOException {
        if (!name.matches("[a-zA-Z0-9_-]{1,48}")) throw new IOException("Invalid palette name");
        var file = folder.resolve(name + ".json");
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > 16384)
            throw new IOException("Invalid palette file");
        return parse(name, Files.newBufferedReader(file));
    }

    static RunePalette parse(String name, Reader input) throws IOException {
        var entries = new LinkedHashMap<String, Shade>();
        try (var json = new JsonReader(input)) {
            json.beginObject();
            while (json.hasNext()) {
                var key = json.nextName();
                if (entries.size() >= LIMIT || key.isBlank() || key.length() > 128 || entries.containsKey(key)
                        || json.peek() != JsonToken.STRING) throw new IOException("Invalid rune entry");
                String hex = json.nextString();
                if (!hex.matches("#[0-9a-fA-F]{6}")) throw new IOException("Expected #RRGGBB");
                entries.put(key, new Shade(entries.size(), Integer.parseInt(hex.substring(1), 16)));
            }
            json.endObject();
            if (entries.isEmpty() || json.peek() != JsonToken.END_DOCUMENT) throw new IOException("Invalid palette");
        } catch (IllegalStateException e) {
            throw new IOException("Expected a JSON object", e);
        }
        return new RunePalette(name, entries);
    }
}
