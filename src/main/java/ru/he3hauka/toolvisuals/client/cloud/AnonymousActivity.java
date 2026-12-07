package ru.he3hauka.toolvisuals.client.cloud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.net.http.HttpRequest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

final class AnonymousActivity {
    private static final long SECOND = 1_000_000_000L;
    private static final String PATH = "/activity/anonymous";
    private static final String HEX_ID = "[a-f0-9]{64}";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Executor NETWORK = Executors.newSingleThreadExecutor(action -> {
        Thread worker = new Thread(action, "ToolVisuals activity");
        worker.setDaemon(true);
        return worker;
    });
    private static final AnonymousActivity RUN = new AnonymousActivity();
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("ToolVisuals/Activity");

    private final String runId;
    private final String key = randomId();
    private String launchTicket;
    private long sequence, nextRequest;
    private int retrySeconds = 2;
    private boolean active, nearbySupported;
    private CompletableFuture<Reply> pending;
    private NearbyClients.Snapshot observations;

    private record Reply(int status, boolean active, boolean launcher, boolean nearbySupported, List<String> nearby) {}

    private AnonymousActivity() {
        String fromLauncher = System.getenv("TOOLVISUALS_ACTIVITY_RUN");
        launchTicket = System.getenv("TOOLVISUALS_ACTIVITY_TICKET");
        if (fromLauncher != null && fromLauncher.matches(HEX_ID) && launchTicket != null && launchTicket.matches(HEX_ID)) {
            runId = fromLauncher;
        } else {
            runId = randomId();
            launchTicket = null;
        }
    }

    static String runId() { return RUN.runId; }
    static void report(Minecraft client, boolean loaded) {
        NearbyClients.updateScope(client, loaded);
        RUN.tick(client, loaded);
    }

    private static String randomId() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private void tick(Minecraft client, boolean loaded) {
        long now = System.nanoTime();
        if (pending != null) {
            if (!pending.isDone()) return;
            Reply reply = pending.getNow(new Reply(0, false, false, false, List.of()));
            pending = null;
            var sent = observations;
            observations = null;
            if (reply.status == 200) {
                NearbyClients.accept(sent, reply.nearby);
                boolean discover = !nearbySupported && reply.nearbySupported;
                nearbySupported = reply.nearbySupported;
                if (active != reply.active) LOG.info("ToolRise activity acknowledged: active={}, launcher={}", reply.active, reply.launcher);
                active = reply.active;
                if (reply.launcher) launchTicket = null;
                retrySeconds = 2;
                nextRequest = discover && loaded ? now : now + 30 * SECOND;
            } else {
                if (reply.status == 400 || reply.status == 401) launchTicket = null;
                if (reply.status == 400) nearbySupported = false;
                retrySeconds = Math.min(60, retrySeconds * 2);
                nextRequest = now + (reply.status == 404 ? 300 : retrySeconds) * SECOND;
                return;
            }
        }
        if (nextRequest != 0 && now - nextRequest < 0 && loaded == active) return;
        // A failed request uses backoff even when the requested activity has changed.
        if (retrySeconds != 2 && now - nextRequest < 0) return;
        String action;
        if (loaded) action = active ? "heartbeat" : "start";
        else if (active) action = "stop";
        else if (launchTicket != null) action = "prepare";
        else return;

        var body = new JsonObject();
        body.addProperty("runId", runId);
        body.addProperty("key", key);
        body.addProperty("sequence", ++sequence);
        body.addProperty("action", action);
        if (launchTicket != null) body.addProperty("ticket", launchTicket);
        observations = loaded && nearbySupported ? NearbyClients.snapshot(client) : null;
        if (observations != null && !observations.observations().isEmpty()) {
            var tags = new JsonArray();
            observations.observations().keySet().forEach(tags::add);
            body.add("nearby", tags);
        }
        pending = CompletableFuture.supplyAsync(() -> send(body), NETWORK);
    }

    private static Reply send(JsonObject body) {
        try {
            if (body.get("action").getAsString().equals("start") || body.get("action").getAsString().equals("prepare")) {
                body.addProperty("version", version("toolvisuals"));
                body.addProperty("minecraft", version("minecraft"));
            }
            var request = VisualsHttp.request(PATH).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
            var response = VisualsHttp.send(request, 2048);
            if (response.status() != 200) return new Reply(response.status(), false, false, false, List.of());
            var result = response.json();
            var confirmed = new ArrayList<String>();
            if (result.get("nearby") instanceof JsonArray tags) {
                for (var tag : tags) {
                    if (confirmed.size() == 32) break;
                    if (tag.isJsonPrimitive() && tag.getAsJsonPrimitive().isString()) confirmed.add(tag.getAsString());
                }
            }
            return new Reply(200, result.get("active").getAsBoolean(), result.get("launcher").getAsBoolean(),
                    response.nearbySupported(), List.copyOf(confirmed));
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        } catch (Exception unavailable) { /* Presence is retried in the background. */ }
        return new Reply(0, false, false, false, List.of());
    }

    private static String version(String mod) {
        return FabricLoader.getInstance().getModContainer(mod).orElseThrow().getMetadata().getVersion().getFriendlyString();
    }
}
