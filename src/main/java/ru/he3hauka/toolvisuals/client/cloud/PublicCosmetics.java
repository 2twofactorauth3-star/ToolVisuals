package ru.he3hauka.toolvisuals.client.cloud;

import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import ru.he3hauka.toolvisuals.client.connection.featured.FeaturedServer;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.cosmetic.cape.CapeDesign;
import ru.he3hauka.toolvisuals.storage.ContentHash;

public final class PublicCosmetics {
    private static final long SECOND = 1_000_000_000L;
    private static final ThreadPoolExecutor WORK = new ThreadPoolExecutor(2, 2, 20, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(8), task -> {
                var thread = new Thread(task, "ToolVisuals public cosmetics");
                thread.setDaemon(true);
                return thread;
            });
    private static final LinkedHashMap<UUID, CompletableFuture<Result<CloudAppearance>>> PROFILES = new LinkedHashMap<>(32, .75f, true);
    private static final LinkedHashMap<String, CompletableFuture<Result<CapeDesign>>> CAPES = new LinkedHashMap<>(16, .75f, true);
    private static long retryAt;
    private record Result<T>(T value, String etag, long refreshAt) { }
    @FunctionalInterface private interface Load<T> { Result<T> get() throws Exception; }

    static { WORK.allowCoreThreadTimeOut(true); }
    private PublicCosmetics() { }

    public static boolean supported(Minecraft client) {
        return FeaturedServer.matches(client.getCurrentServer());
    }

    static boolean visible(Minecraft client, UUID actor) {
        if (ReplayScope.active() || client.player == null || client.level == null) return false;
        var target = client.level.getPlayerByUUID(actor);
        return target != null && target != client.player && !target.isSpectator() && !target.isInvisibleTo(client.player);
    }

    public static CapeDesign cape(Minecraft client, UUID actor) {
        var profile = profile(client, actor);
        if (profile == null || profile.capeHash() == null) return null;
        String hash = profile.capeHash();
        return cached(CAPES, hash, 96, old -> loadCape(hash));
    }

    public static ru.he3hauka.toolvisuals.cosmetic.accessory.AccessoryLook accessory(Minecraft client, UUID actor) {
        var profile = profile(client, actor);
        return profile == null ? null : profile.accessory();
    }

    public static Boolean badge(Minecraft client, UUID actor) {
        var appearance = profile(client, actor);
        return appearance == null ? null : appearance.badge();
    }

    private static CloudAppearance profile(Minecraft client, UUID actor) {
        return supported(client) && visible(client, actor)
                ? cached(PROFILES, actor, 256, old -> loadProfile(actor, old)) : null;
    }

    private static Result<CloudAppearance> loadProfile(UUID actor, Result<CloudAppearance> old) throws Exception {
        var request = VisualsHttp.request("/cosmetics/realm%3Atoolrise/" + actor);
        if (old != null && old.etag() != null) request.header("If-None-Match", old.etag());
        var response = VisualsHttp.send(request.GET().build(), 8192);
        long now = System.nanoTime();
        return switch (response.status()) {
            case 200 -> new Result<>(CloudAppearance.read(response.json()), response.etag(), now + 30 * SECOND);
            case 304 -> new Result<>(old.value(), old.etag(), now + 30 * SECOND);
            case 404 -> new Result<>(null, null, now + 10 * SECOND);
            case 429 -> new Result<>(null, null, now + 60 * SECOND);
            default -> new Result<>(null, null, now + 20 * SECOND);
        };
    }

    private static Result<CapeDesign> loadCape(String hash) throws Exception {
        var response = VisualsHttp.send(VisualsHttp.request("/capes/" + hash).GET().build(), 20482);
        if (response.status() != 200 || !hash.equals(ContentHash.sha256(response.bytes()))) {
            return new Result<>(null, null, System.nanoTime() + 30 * SECOND);
        }
        var cape = CapeDesign.animation(response.bytes());
        if (cape.frameCount > 4 || cape.frameCount > 1 && cape.fps > 5) throw new IllegalArgumentException("Invalid published cape");
        return new Result<>(cape, null, System.nanoTime() + 300 * SECOND);
    }

    private interface Refresh<T> { Result<T> get(Result<T> old) throws Exception; }

    private static <K, T> T cached(LinkedHashMap<K, CompletableFuture<Result<T>>> cache, K key, int limit, Refresh<T> reader) {
        long now = System.nanoTime();
        var entry = cache.get(key);
        var old = entry == null ? null : entry.getNow(null);
        if (entry != null && old == null) return null;
        if (old != null && old.refreshAt() - now > 0) return old.value();
        if (retryAt != 0 && retryAt - now > 0) return null;
        try {
            var pending = CompletableFuture.supplyAsync(() -> safeLoad(() -> reader.get(old)), WORK);
            cache.put(key, pending);
            if (cache.size() > limit) cache.pollFirstEntry();
        } catch (RejectedExecutionException full) {
            retryAt = now + SECOND;
        }
        // Expired entries are hidden until the service confirms they are still public.
        return null;
    }

    private static <T> Result<T> safeLoad(Load<T> task) {
        try { return task.get(); }
        catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
        catch (Exception unavailable) { /* Network and malformed data both expire the cached result. */ }
        return new Result<>(null, null, System.nanoTime() + 20 * SECOND);
    }
}
