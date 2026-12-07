package ru.he3hauka.toolvisuals.client.minigame.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import ru.he3hauka.toolvisuals.client.cloud.CloudScreen;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.screen.VisualEditorScreen;
import ru.he3hauka.toolvisuals.client.minigame.CloudMiniGames;
import ru.he3hauka.toolvisuals.client.minigame.MiniGamesClient;
import ru.he3hauka.toolvisuals.minigame.GameKind;

import static ru.he3hauka.toolvisuals.client.minigame.ui.MiniGameLibraryScreen.text;

final class CloudMiniGameScreen extends VisualEditorScreen {
    private final GameKind kind;
    private CloudMiniGames.Game game;
    private boolean connected, busy;

    CloudMiniGameScreen(Screen parent, GameKind kind) {
        super(parent, text("multiplayer"));
        this.kind = kind;
    }

    @Override protected void init() {
        frame(430, 225);
        connected = CloudMiniGames.connected(); game = CloudMiniGames.game(); busy = CloudMiniGames.busy();
        button(18, 176, 120, 29, text("back"), null, this::onClose, null);
        if (!connected) {
            button(18, 112, 394, 34, text("cloud_room"), null, () -> minecraft.gui.setScreen(new CloudScreen(this, true)), null);
        } else if (game == null) {
            button(18, 112, 394, 34, text("cloud_invite", text("game." + kind.key)), null,
                    () -> CloudMiniGames.invite(kind), null).active = !busy;
        } else if (game.status().equals("invited") && game.seat() == 2) {
            button(18, 112, 190, 34, text("cloud_accept"), null, () -> CloudMiniGames.answer(true), null).active = !busy;
            button(220, 112, 192, 34, text("cloud_decline"), null, () -> CloudMiniGames.answer(false), null).active = !busy;
        } else if (game.status().equals("invited")) {
            button(18, 112, 394, 34, text("cancel"), null, MiniGamesClient::stop, null).active = !busy;
        } else {
            button(18, 112, 190, 34, text("resume"), null,
                    () -> minecraft.gui.setScreen(new MiniGamePlayScreen(this)), null);
            button(220, 112, 192, 34, text("finish"), null, MiniGamesClient::stop, null);
        }
    }

    @Override public void tick() {
        var current = CloudMiniGames.game();
        if (game != null && game.status().equals("invited") && current != null
                && current.status().equals("playing") && current.id().equals(game.id())) {
            minecraft.gui.setScreen(new MiniGamePlayScreen(this));
            return;
        }
        if (game != current || busy != CloudMiniGames.busy() || connected != CloudMiniGames.connected()) rebuildWidgets();
    }

    @Override protected void paint(GuiGraphicsExtractor graphics, int mx, int my) {
        String key = !connected ? "cloud_room_hint" : game == null ? "cloud_ready"
                : game.status().equals("invited") ? game.seat() == 1 ? "cloud_waiting" : "cloud_received" : "cloud_ready";
        var caption = text(key, game == null ? "" : text("game." + game.round().kind.key));
        UiPaint.centered(graphics, UiPaint.fit(graphics, caption, 392, .8f), px + 18, py + 65, 394, 28, .8f, palette.text, 1);
    }
}
