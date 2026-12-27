package ru.he3hauka.toolvisuals.client.replay.video;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import ru.he3hauka.toolvisuals.client.optimization.diagnostics.PerformanceAnalyzer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.Connection;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.chat.message.ChatMessages;
import ru.he3hauka.toolvisuals.client.connection.holyworld.HolyWorldClient;
import ru.he3hauka.toolvisuals.client.diagnostics.error.ClientErrors;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.module.VisualSetting;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.client.replay.ui.ReplayViewerScreen;

public final class ClipRecorder implements ClientModInitializer {
    private static volatile ClipSession session;
    private static Connection owner;
    private static KeyMapping key;
    private static long displayed;
    private static String label;

    @Override public void onInitializeClient() {
        key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.toolvisuals.clip", InputConstants.Type.KEYBOARD,
                InputConstants.KEY_F9, ToolVisualsClient.replayKey.getCategory()));
        ClientTickEvents.END_CLIENT_TICK.register(ClipRecorder::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            var current = session;
            if (current != null) current.shutdown();
            GpuCapture.release();
        });
    }

    public static Path directory(Minecraft client) {
        return client.gameDirectory.toPath().resolve("toolvisuals/clips").toAbsolutePath().normalize();
    }

    private static Connection allowed(Minecraft client) {
        var listener = client.getConnection();
        if (listener == null || client.level == null || client.player == null || ReplayScope.active()
                || client.gui.screen() instanceof ReplayViewerScreen
                || !ToolVisualsClient.CONFIG.available(VisualModule.REPLAY)) return null;
        var connection = listener.getConnection();
        return HolyWorldClient.captureAllowed(client, connection) ? connection : null;
    }

    public static boolean recording() {
        var current = session;
        return current != null && !current.stopping();
    }

    private static void tick(Minecraft client) {
        if (session != null && allowed(client) != owner) session.stop();
        while (key.consumeClick()) {
            if (session != null) {
                session.stop();
                ChatMessages.notice("replay.clip_stop");
            } else if (client.gui.screen() == null && client.gui.overlay() == null && client.isWindowActive()) {
                start(client);
            }
        }
    }

    private static void start(Minecraft client) {
        owner = allowed(client);
        if (owner == null) {
            ChatMessages.notice("replay.clip_unavailable");
            return;
        }
        if (!com.sun.jna.Platform.isWindows()) {
            ChatMessages.notice("replay.clip_windows");
            owner = null;
            return;
        }
        var config = ToolVisualsClient.CONFIG;
        var format = ClipFormat.select((int) config.value(VisualSetting.CLIP_RESOLUTION),
                (int) config.value(VisualSetting.CLIP_FPS));
        displayed = -1;
        session = new ClipSession(format, directory(client), (path, error) -> client.execute(() -> {
            GpuCapture.release();
            session = null;
            owner = null;
            if (error != null) {
                ClientErrors.report("Record video clip", error);
                ChatMessages.notice("replay.clip_error");
            }
            if (path != null) ChatMessages.notice("replay.clip_saved", path.getFileName().toString());
        }));
        ChatMessages.notice("replay.clip_start", format.height() + "p", format.fps());
    }

    public static void frame(Minecraft client, RenderTarget target) {
        var current = session;
        if (current == null || current.stopping()) return;
        if (allowed(client) != owner) {
            current.stop();
            return;
        }
        long started = PerformanceAnalyzer.start();
        try {
            var frame = current.request(target.width, target.height);
            if (frame != null) GpuCapture.copy(target, frame);
        } catch (RuntimeException | LinkageError error) {
            current.fail(error);
        } finally {
            PerformanceAnalyzer.end(PerformanceAnalyzer.Part.Recording, started);
        }
    }

    public static void indicator(GuiGraphicsExtractor graphics) {
        var current = session;
        if (current == null || current.stopping()) return;
        long elapsed = current.elapsed();
        long seconds = elapsed / 1_000_000_000L;
        if (seconds != displayed || elapsed == 0) {
            displayed = elapsed == 0 ? -1 : seconds;
            label = elapsed == 0 ? "REC …" : "REC  " + seconds / 60 + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60;
        }
        String caption = label;
        if (current.optimized() && current.dropped() > 0) {
            caption += "   " + ru.he3hauka.toolvisuals.client.localization.UiI18n.tr("toolvisuals.tune.dropped")
                    .getString() + " " + current.dropped();
        }
        float width = UiPaint.textWidth(graphics, caption, .85f) + 22;
        float x = (graphics.guiWidth() - width) / 2;
        UiPaint.rounded(graphics, x, 5, width, 16, 7, 0xD017111A);
        UiPaint.rounded(graphics, x + 6, 10, 6, 6, 3, 0xFFFF445D);
        UiPaint.baseline(graphics, caption, x + 16, UiPaint.textBaseline(graphics, 5, 16, .85f), .85f, 0xFFFFF1F4, 1);
    }
}
