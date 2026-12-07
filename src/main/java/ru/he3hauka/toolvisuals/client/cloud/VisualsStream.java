package ru.he3hauka.toolvisuals.client.cloud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.ArrayDeque;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ThreadLocalRandom;

final class VisualsStream {
    private final VisualsIdentity identity;
    private final ArrayDeque<JsonObject> outbound = new ArrayDeque<>();
    private CompletableFuture<WebSocket> opening, sending;
    private Wire wire;
    private WebSocket socket;
    private JsonObject room;
    private String joinCode, streamId;
    private long revision, generation, sentGeneration, activitySeq, nextHeartbeat, retryAt, clockOffset, settledScope;
    private String contextId, awaitingScope;
    private int retrySeconds = 1;
    private boolean ready, active, terminal, greeted;
    private String error;

    VisualsStream(VisualsIdentity identity) { this.identity = identity; }

    void tick(boolean loaded, boolean changed) {
        long now = System.nanoTime();
        if (changed) {
            generation++;
            contextId = loaded ? VisualsIdentity.random() : null;
            room = null;
            joinCode = null;
            outbound.clear();
            awaitingScope = null;
            if (ready && active) activity("activity.stop");
            active = false;
        }
        if (terminal) return;
        if (socket != null && (wire.failed || socket.isOutputClosed())) {
            terminal = wire.code == 4001;
            reset(now);
            if (terminal) return;
        }
        if (opening != null && opening.isDone()) {
            try { socket = opening.join(); }
            catch (RuntimeException failure) {
                if (failure.getCause() instanceof WebSocketHandshakeException handshake) {
                    var response = handshake.getResponse();
                    var nonce = response.headers().firstValue("DPoP-Nonce");
                    nonce.ifPresent(identity::acceptNonce);
                    terminal = response.statusCode() == 401 && nonce.isEmpty();
                    if (response.statusCode() == 429) retrySeconds = 60;
                }
                reset(now);
            } finally { opening = null; }
        }
        if (socket == null && opening == null && loaded && (retryAt == 0 || now - retryAt >= 0)) open(now);
        if (socket == null) return;
        for (int i = 0; i < 32; i++) {
            var message = wire.inbound.poll();
            if (message == null) break;
            try { accept(message); }
            catch (RuntimeException invalid) { reset(now); return; }
        }
        if (terminal) { reset(now); return; }
        if (ready) {
            if (sentGeneration != generation && awaitingScope == null) {
                var scope = message(loaded ? "scope.enter" : "scope.leave");
                scope.addProperty("scopeGeneration", generation);
                if (loaded) scope.addProperty("contextId", contextId);
                send(scope);
                awaitingScope = scope.get("requestId").getAsString();
                sentGeneration = generation;
            }
            if (loaded && !active) {
                activity("activity.start");
                active = true;
                nextHeartbeat = now + 30_000_000_000L;
            } else if (active && !loaded) {
                activity("activity.stop");
                active = false;
            } else if (loaded && now - nextHeartbeat >= 0) {
                activity("activity.heartbeat");
                nextHeartbeat = now + 30_000_000_000L;
            }
        }
        if (sending != null && sending.isCompletedExceptionally()) { reset(now); return; }
        if ((sending == null || sending.isDone()) && !outbound.isEmpty()) {
            sending = socket.sendText(outbound.removeFirst().toString(), true);
        }
    }

    private void open(long now) {
        try {
            wire = new Wire();
            opening = identity.stream(wire);
            var hello = new JsonObject();
            hello.addProperty("type", "hello");
            hello.addProperty("protocol", 1);
            var capabilities = new JsonArray();
            capabilities.add("room-v1");
            hello.add("capabilities", capabilities);
            send(hello);
        } catch (Exception unavailable) { reset(now); }
    }

    private void reset(long now) {
        if (socket != null) socket.abort();
        socket = null;
        sending = null;
        ready = active = greeted = false;
        revision = 0;
        streamId = null;
        awaitingScope = null;
        sentGeneration = -1;
        room = null;
        outbound.clear();
        retryAt = now + (long) (ThreadLocalRandom.current().nextDouble(.75, 1) * retrySeconds * 1_000_000_000L);
        retrySeconds = Math.min(60, retrySeconds * 2);
    }

    private void accept(JsonObject body) {
        switch (body.get("type").getAsString()) {
            case "welcome" -> {
                greeted = true;
                clockOffset = body.get("serverNow").getAsLong() - System.currentTimeMillis();
            }
            case "snapshot" -> {
                if (!greeted) throw new IllegalStateException("Visuals stream did not send welcome");
                ready = true;
                retrySeconds = 1;
                streamId = body.get("streamId").getAsString();
                revision = body.get("rev").getAsLong();
                long remoteGeneration = body.get("scopeGeneration").getAsLong();
                settledScope = remoteGeneration;
                if (remoteGeneration == generation) {
                    sentGeneration = generation;
                    room = roomValue(body);
                }
            }
            case "delta" -> {
                if (!body.get("streamId").getAsString().equals(streamId) || body.get("baseRev").getAsLong() != revision) {
                    room = null;
                    var resync = new JsonObject();
                    resync.addProperty("type", "resync");
                    send(resync);
                    return;
                }
                revision = body.get("rev").getAsLong();
                if (body.get("scopeGeneration").getAsLong() != generation) return;
                for (var change : body.getAsJsonArray("changes")) {
                    if ("room.replace".equals(change.getAsJsonObject().get("type").getAsString())) {
                        room = roomValue(change.getAsJsonObject());
                    }
                }
            }
            case "ack" -> {
                if (body.has("requestId") && body.get("requestId").getAsString().equals(awaitingScope)) {
                    settledScope = body.get("scopeGeneration").getAsLong();
                    awaitingScope = null;
                }
                if (body.has("joinCode") && settledScope == generation) joinCode = body.get("joinCode").getAsString();
                if (body.has("activitySeq") && body.get("activitySeq").getAsLong() == activitySeq
                        && !body.get("active").getAsBoolean()) active = false;
            }
            case "error" -> {
                error = body.get("code").getAsString();
                if (body.has("requestId") && body.get("requestId").getAsString().equals(awaitingScope)) {
                    awaitingScope = null;
                    sentGeneration = -1;
                    if ("REV_CONFLICT".equals(error)) {
                        var resync = new JsonObject();
                        resync.addProperty("type", "resync");
                        send(resync);
                    }
                }
            }
            default -> { }
        }
    }

    private static JsonObject roomValue(JsonObject value) {
        return value.get("room").isJsonObject() ? value.getAsJsonObject("room") : null;
    }

    private void activity(String type) {
        var body = message(type);
        body.addProperty("activitySeq", ++activitySeq);
        if (!type.equals("activity.stop")) {
            body.addProperty("loadedWorld", true);
            body.addProperty("replay", false);
        }
        send(body);
    }

    boolean command(JsonObject command, boolean inRoom) {
        if (!ready || contextId == null || settledScope != generation || (inRoom && room == null)) return false;
        command.addProperty("scopeGeneration", generation);
        if (inRoom) command.add("roomId", room.get("roomId"));
        return send(command);
    }

    private boolean send(JsonObject body) {
        if (outbound.size() >= 24) {
            if (wire != null) wire.failed = true;
            return false;
        }
        outbound.addLast(body);
        return true;
    }

    static JsonObject message(String type) {
        var body = new JsonObject();
        body.addProperty("type", type);
        body.addProperty("requestId", VisualsIdentity.random());
        return body;
    }

    JsonObject room() { return room; }
    String joinCode() { return joinCode; }
    String takeError() { String value = error; error = null; return value; }
    long serverNow() { return System.currentTimeMillis() + clockOffset; }
    boolean online() { return ready; }
    boolean scopeReady() { return ready && contextId != null && settledScope == generation; }
    long scopeGeneration() { return generation; }
    boolean expired() { return terminal || wire != null && wire.code == 4001; }

    void close() {
        if (opening != null) opening.thenAccept(WebSocket::abort);
        if (socket != null) socket.abort();
    }

    private static final class Wire implements WebSocket.Listener {
        private final ArrayBlockingQueue<JsonObject> inbound = new ArrayBlockingQueue<>(32);
        private final StringBuilder fragments = new StringBuilder();
        private volatile boolean failed;
        private volatile int code;

        @Override public void onOpen(WebSocket ws) { ws.request(1); }
        @Override public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            try {
                if (fragments.length() + data.length() > 16384) throw new IllegalArgumentException();
                fragments.append(data);
                if (last) {
                    boolean accepted = inbound.offer(JsonParser.parseString(fragments.toString()).getAsJsonObject());
                    fragments.setLength(0);
                    if (!accepted) throw new IllegalArgumentException();
                }
                ws.request(1);
            } catch (RuntimeException invalid) { failed = true; ws.abort(); }
            return null;
        }
        @Override public CompletionStage<?> onClose(WebSocket ws, int status, String reason) {
            code = status; failed = true; return null;
        }
        @Override public void onError(WebSocket ws, Throwable error) { failed = true; }
    }
}
