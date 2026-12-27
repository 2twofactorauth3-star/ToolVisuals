package ru.he3hauka.toolvisuals.client.animation;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import ru.he3hauka.toolvisuals.client.storage.JsonFile;

public final class DanceLibrary {
    private static final Gson JSON = new Gson();
    public static final int COUNT = 4;
    private final JsonFile[] files = new JsonFile[COUNT];
    private final DanceClip[] drafts = new DanceClip[COUNT];
    private final DanceClip[] saved = new DanceClip[COUNT];

    public DanceLibrary(Path folder) {
        for (int i = 0; i < COUNT; i++) {
            files[i] = new JsonFile(folder.resolve("slot-" + (i + 1) + ".json"), 65536);
        }
    }

    public DanceClip load(int slot) throws IOException {
        if (drafts[slot] == null) {
            DanceClip loaded = files[slot].read(value -> Objects.requireNonNull(JSON.fromJson(value, DanceClip.class)));
            drafts[slot] = saved[slot] = loaded == null ? DanceClip.empty() : loaded;
        }
        return drafts[slot];
    }

    public void edit(int slot, DanceClip draft) {
        if (drafts[slot] == null) throw new IllegalStateException("Slot unavailable");
        drafts[slot] = Objects.requireNonNull(draft);
    }

    public boolean modified(int slot) {
        return !Objects.equals(saved[slot], drafts[slot]);
    }

    public void save(int slot) throws IOException {
        var clip = load(slot);
        files[slot].write(JSON.toJson(clip));
        saved[slot] = clip;
    }
}
