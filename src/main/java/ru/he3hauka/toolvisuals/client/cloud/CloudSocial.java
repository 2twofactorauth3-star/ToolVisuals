package ru.he3hauka.toolvisuals.client.cloud;

import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class CloudSocial {
    public record Scope(String sessionId, long generation, String roomId, String peerSession) {}
    private record Session(Scope scope, VisualsIdentity identity) {}

    private static final ThreadPoolExecutor REQUESTS = new ThreadPoolExecutor(1, 1, 20, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(12), task -> {
                var thread = new Thread(task, "ToolVisuals private social API");
                thread.setDaemon(true);
                return thread;
            });
    private static volatile Session session;

    static { REQUESTS.allowCoreThreadTimeOut(true); }

    private CloudSocial() {}

    static void update(VisualsIdentity identity, VisualsStream stream, boolean loaded) {
        if (!loaded || stream == null || !stream.scopeReady()) { session = null; return; }
        String roomId = null, peer = null;
        var room = stream.room();
        if (room != null) {
            try {
                roomId = room.get("roomId").getAsString();
                for (var entry : room.getAsJsonArray("participants")) {
                    String member = entry.getAsJsonObject().get("sessionId").getAsString();
                    if (!member.equals(identity.sessionId())) peer = member;
                }
            } catch (RuntimeException invalid) {
                roomId = peer = null;
            }
        }
        var scope = new Scope(identity.sessionId(), stream.scopeGeneration(), roomId, peer);
        var current = session;
        if (current == null || !current.scope.equals(scope)) session = new Session(scope, identity);
    }

    public static Scope scope() {
        var current = session;
        return current == null ? null : current.scope;
    }

    public static CompletableFuture<JsonObject> request(Scope expected, String method, String path, JsonObject body) {
        var current = session;
        if (current == null || !Objects.equals(current.scope, expected))
            return CompletableFuture.failedFuture(new IllegalStateException("ToolRise scope changed"));
        var request = new CompletableFuture<JsonObject>();
        try {
            REQUESTS.execute(() -> {
                if (session != current || request.isCancelled()) { request.cancel(false); return; }
                try {
                    var reply = current.identity.gameJson(method, path, body);
                    if (session != current) request.cancel(false);
                    else request.complete(reply);
                } catch (Exception error) { request.completeExceptionally(error); }
            });
        } catch (RejectedExecutionException full) { request.completeExceptionally(full); }
        return request;
    }

    public static JsonObject command(String type) { return VisualsStream.message(type); }
    static void clear() { session = null; }
    static void shutdown() { clear(); REQUESTS.shutdownNow(); }
}
