package ru.he3hauka.toolvisuals.client.minigame;

import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.chat.message.ChatMessages;
import ru.he3hauka.toolvisuals.client.cloud.CloudSocial;
import ru.he3hauka.toolvisuals.minigame.GameKind;
import ru.he3hauka.toolvisuals.minigame.GameRound;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.MINIGAMES_INVITATIONS;

public final class CloudMiniGames {
    public record Game(String id, String status, int seat, GameRound round) {}
    private static final String PATH = "/minigames/current";
    private static CloudSocial.Scope scope;
    private static CompletableFuture<Game> pending;
    private static Game game;
    private static long nextPoll;
    private static int failures;
    private static boolean leaving;

    private CloudMiniGames() {}
    public static boolean connected() {
        var current = CloudSocial.scope();
        return current != null && current.peerSession() != null;
    }
    public static Game game() { return connected() && Objects.equals(scope, CloudSocial.scope()) ? game : null; }
    public static boolean busy() { return pending != null; }
    public static GameRound round() {
        var current = game();
        return current == null || current.status.equals("invited") || leaving ? null : current.round;
    }

    static void tick(boolean enabled) {
        var current = connected() ? CloudSocial.scope() : null;
        if (!Objects.equals(scope, current)) {
            if (pending != null) pending.cancel(false);
            pending = null; game = null; leaving = false; scope = current; nextPoll = 0; failures = 0;
        }
        if (scope == null) return;
        long now = System.nanoTime();
        if (pending != null) {
            if (!pending.isDone()) return;
            try {
                var previous = game;
                game = pending.join();
                if (game == null) leaving = false;
                if (game != null && previous != null && game.id.equals(previous.id)
                        && game.round.revision == previous.round.revision) {
                    game = game.status.equals(previous.status) && game.seat == previous.seat ? previous
                            : new Game(game.id, game.status, game.seat, previous.round);
                }
                if (enabled && game != null && game.seat == 2 && game.status.equals("invited")
                        && (previous == null || !game.id.equals(previous.id))
                        && ToolVisualsClient.CONFIG.flag(MINIGAMES_INVITATIONS)) ChatMessages.notice("minigames.cloud_received");
                failures = 0;
            } catch (RuntimeException error) {
                if (leaving) game = null;
                if (++failures == 1) ChatMessages.notice("minigames.cloud_unavailable");
            }
            pending = null;
            nextPoll = now + (failures == 0 ? 1_500_000_000L : Math.min(60, 1L << Math.min(failures, 6)) * 1_000_000_000L);
        }
        if (game != null && (leaving || !enabled)) {
            if (failures == 0 || now - nextPoll >= 0) send("leave", null);
            return;
        }
        if (!enabled) return;
        if (game != null && game.seat == 2 && game.status.equals("invited")
                && !ToolVisualsClient.CONFIG.flag(MINIGAMES_INVITATIONS)) {
            if (failures == 0 || now - nextPoll >= 0) send("decline", null);
            return;
        }
        if (nextPoll == 0 || now - nextPoll >= 0)
            pending = CloudSocial.request(scope, "GET", PATH, null).thenApply(reply -> read(reply, current));
    }

    public static boolean invite(GameKind kind) {
        if (game() != null && !game.status.equals("finished")) return false;
        return send("invite", body -> body.addProperty("kind", kind.id));
    }

    public static boolean answer(boolean accept) {
        var invitation = game();
        if (invitation == null || invitation.seat != 2 || !invitation.status.equals("invited")
                || accept && !ToolVisualsClient.CONFIG.flag(MINIGAMES_INVITATIONS)) return false;
        return send(accept ? "accept" : "decline", null);
    }

    static void move(int first, int second) {
        var match = game();
        if (match == null || !match.status.equals("playing") || match.round.turn != match.seat) return;
        send("move", body -> {
            body.addProperty("revision", match.round.revision);
            body.addProperty("first", first);
            body.addProperty("second", second);
        });
    }

    static void leave() {
        if (game() == null) return;
        leaving = true;
        send("leave", null);
    }

    private static boolean send(String type, java.util.function.Consumer<JsonObject> content) {
        var current = CloudSocial.scope();
        if (current == null || !current.equals(scope) || pending != null || !connected()) return false;
        var body = roomCommand(current, type);
        if (!type.equals("invite")) {
            if (game == null) return false;
            body.addProperty("gameId", game.id);
        }
        if (content != null) content.accept(body);
        pending = CloudSocial.request(current, "POST", PATH, body).thenApply(reply -> read(reply, current));
        if (!type.equals("leave")) leaving = false;
        return true;
    }

    public static JsonObject roomCommand(CloudSocial.Scope scope, String type) {
        var body = CloudSocial.command(type);
        body.addProperty("roomId", scope.roomId());
        body.addProperty("scopeGeneration", scope.generation());
        return body;
    }

    public static Game read(JsonObject reply, CloudSocial.Scope scope) {
        var value = reply.get("game");
        if (value == null || value.isJsonNull()) return null;
        var body = value.getAsJsonObject();
        if (!scope.roomId().equals(body.get("roomId").getAsString())) throw new IllegalArgumentException("Minigame room changed");
        String first = body.get("first").getAsString(), second = body.get("second").getAsString();
        int seat = scope.sessionId().equals(first) && scope.peerSession().equals(second) ? 1
                : scope.sessionId().equals(second) && scope.peerSession().equals(first) ? 2 : 0;
        if (seat == 0) throw new IllegalArgumentException("Unexpected minigame members");
        var kind = GameKind.values()[body.get("kind").getAsInt()];
        var moves = body.getAsJsonArray("history");
        if (moves.size() > kind.maximumMoves * 2) throw new IllegalArgumentException("Minigame history exceeds the game");
        int[] history = new int[moves.size()];
        for (int i = 0; i < history.length; i++) history[i] = moves.get(i).getAsInt();
        var round = new GameRound(kind, Long.parseLong(body.get("seed").getAsString()), history);
        String status = body.get("status").getAsString();
        if (round.revision != body.get("revision").getAsInt() || round.turn != body.get("turn").getAsInt()
                || round.winner != body.get("winner").getAsInt()
                || !switch (status) {
                    case "invited" -> round.revision == 0;
                    case "playing" -> round.winner == 0;
                    case "finished" -> round.winner != 0;
                    default -> false;
                }) throw new IllegalArgumentException("Invalid minigame snapshot");
        return new Game(body.get("gameId").getAsString(), status, seat, round);
    }
}
