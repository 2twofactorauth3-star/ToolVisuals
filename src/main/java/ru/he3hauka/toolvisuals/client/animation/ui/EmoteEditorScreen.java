package ru.he3hauka.toolvisuals.client.animation.ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.client.animation.*;
import ru.he3hauka.toolvisuals.client.animation.DanceClip.Key;
import ru.he3hauka.toolvisuals.client.cosmetic.preview.PlayerPreview;
import ru.he3hauka.toolvisuals.client.gui.module.VisualsButton;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.screen.VisualEditorScreen;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;

public final class EmoteEditorScreen extends VisualEditorScreen {
    private final DanceLibrary library = new DanceLibrary(FabricLoader.getInstance().getConfigDir().resolve("toolvisuals/emotes"));
    private final VisualsButton[] slots = new VisualsButton[DanceLibrary.COUNT];
    private DanceClip clip;
    private VisualsButton view, exit;
    private int slot, joint, selected, current;
    private float yaw = 180;
    private long started;
    private String status = "local";
    private boolean leaving;

    public EmoteEditorScreen(Screen parent) {
        super(parent, UiI18n.tr("toolvisuals.emotes.studio"));
    }

    private static Component label(String key, Object... args) {
        return UiI18n.tr("toolvisuals.studio." + key, args);
    }

    @Override protected void init() {
        frame(800, 584);
        for (int i = 0; i < slots.length; i++) {
            int id = i;
            slots[i] = button(22 + i * 104, 60, 98, 28, label("slot", i + 1), null, () -> {
                slot = id;
                selected = 0;
                status = "local";
                started = 0;
                leaving = false;
                rebuildWidgets();
            }, () -> slot == id);
        }
        exit = button(22, 532, 240, 32, tr("cancel"), UiPaint.Icon.BACK, this::onClose, null);
        try {
            clip = library.load(slot);
        } catch (IOException error) {
            status = "error";
            clip = null;
            return;
        }
        field(554, 60, 218, clip.name(), 24, name -> update(new DanceClip(name, clip.frames())));
        slider(22, 404, 308, label("view"), 0, 360, 1, () -> yaw, v -> yaw = (float)v, EmoteEditorScreen::degrees);
        for (int i = 0; i < 7; i++) {
            int id = i;
            button(350 + i % 3 * 145, 104 + i / 3 * 34, 138, 28, label("joint" + id), null,
                    () -> { joint = id; rebuildWidgets(); }, () -> joint == id);
        }
        button(495, 172, 138, 28, label("reset"), null, () -> {
            int axis = joint * 3;
            change(key().rotate(axis, 0).rotate(axis + 1, 0).rotate(axis + 2, 0));
            rebuildWidgets();
        }, null);
        button(640, 172, 138, 28, label("mirror"), null, () -> { change(key().mirrored()); rebuildWidgets(); }, null);
        for (int i = 0; i < 3; i++) {
            int axis = joint * 3 + i;
            slider(350, 210 + i * 37, 428, Component.literal("XYZ".substring(i, i + 1)), -180, 180, 1,
                    () -> key().angles().get(axis), v -> change(key().rotate(axis, (int)v)), EmoteEditorScreen::degrees);
        }
        slider(350, 321, 428, label("lift"), -30, 60, 1, () -> key().lift(),
                v -> change(new Key(key().ticks(), key().angles(), (int)v)), v -> (int)v + " cm");
        slider(350, 358, 428, label("time"), 2, 100, 1, () -> key().ticks(),
                v -> change(new Key((int)v, key().angles(), key().lift())), v -> String.format(Locale.ROOT, "%.2f s", v / 20));
        button(350, 404, 210, 30, label("add"), null, () -> resizeClip(true), null).active = clip.frames().size() < DanceClip.LIMIT;
        button(568, 404, 210, 30, label("remove"), null, () -> resizeClip(false), null).active = clip.frames().size() > 1;
        for (int i = 0; i < clip.frames().size(); i++) {
            int index = i;
            button(22 + i * 63, 450, 59, 30, Component.literal(Integer.toString(i + 1)), null,
                    () -> { selected = index; started = 0; rebuildWidgets(); }, () -> current == index);
        }
        view = button(276, 532, 126, 32, label("preview"), null,
                () -> started = started == 0 ? System.nanoTime() : 0, () -> started != 0);
        button(410, 532, 126, 32, label("save"), UiPaint.Icon.CHECK, () -> save(false), null);
        button(544, 532, 234, 32, label("play"), null, () -> save(true), null);
    }

    private static String degrees(double value) {
        return (int)value + "°";
    }

    private Key key() {
        return clip.frames().get(selected);
    }

    private void update(DanceClip next) {
        started = 0;
        leaving = false;
        status = "local";
        library.edit(slot, clip = next);
    }

    private void change(Key pose) {
        var frames = new ArrayList<>(clip.frames());
        frames.set(selected, pose);
        update(new DanceClip(clip.name(), frames));
    }

    private void resizeClip(boolean add) {
        var frames = new ArrayList<>(clip.frames());
        if (add) frames.add(selected + 1, key());
        else frames.remove(selected);
        selected = add ? selected + 1 : Math.min(selected, frames.size() - 1);
        update(new DanceClip(clip.name(), frames));
        rebuildWidgets();
    }

    private void save(boolean play) {
        try {
            library.save(slot);
            leaving = false;
            status = "saved";
            if (!play) return;
            for (int i = 0; i < slots.length; i++) if (library.modified(i)) {
                status = "other";
                return;
            }
            if (Emotes.startCustom(clip)) minecraft.gui.setScreen(null);
            else status = "unavailable";
        } catch (IOException failure) {
            status = "error";
        }
    }

    @Override public void onClose() {
        if (!leaving) for (int i = 0; i < slots.length; i++) if (library.modified(i)) {
            leaving = true;
            return;
        }
        super.onClose();
    }

    @Override protected void paint(GuiGraphicsExtractor g, int mx, int my) {
        for (int i = 0; i < slots.length; i++) {
            slots[i].setMessage(label("slot", (i + 1) + (library.modified(i) ? " *" : "")));
        }
        exit.setMessage(leaving ? label("leave") : tr("cancel"));
        UiPaint.text(g, UiPaint.fit(g, label(status), 750, .78f), px + 22, py + 496, .78f, palette.muted, 1);
        if (clip == null) return;
        UiPaint.text(g, label("name"), px + 444, py + 69, .76f, palette.muted, 1);
        UiPaint.rounded(g, px + 22, py + 104, 308, 286, 12, palette.field);
        view.setMessage(label(started == 0 ? "preview" : "pause"));
        double age = started == 0 ? 0 : (System.nanoTime() - started) / 5e7 % clip.duration();
        current = started == 0 ? selected : clip.index(age);
        if (minecraft.player == null) return;
        var state = PlayerPreview.prepare(minecraft.player, false, false);
        state.bodyRot = yaw;
        ((EmoteVisualState)state).toolvisuals$emote(started == 0 ? key().pose() : clip.sample(age));
        PlayerPreview.draw(g, state, px + 24, py + 106, 304, 282, 89, 1.05f);
    }
}
