package ru.he3hauka.toolvisuals.client.cloud;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.entity.player.Player;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.optimization.hud.PlayerRoster;
import ru.he3hauka.toolvisuals.storage.ContentHash;

/** Anonymous observations belong to the current connection and never supply a player roster. */
public final class NearbyClients {
    private static final int LIMIT = 32;
    private static final long MAX_AGE = 75_000_000_000L;
    private static Scope scope;
    private static Set<Peer> matched = Set.of();
    private static long matchedAt;

    private record Scope(Object connection, Object world, Object player, String namespace) {}
    record Peer(UUID uuid, int entityId) {}
    record Snapshot(Scope scope, Map<String, Peer> observations) {}

    private NearbyClients() {}

    static void updateScope(Minecraft client, boolean loaded) {
        var server = client.getCurrentServer();
        if (!loaded || server == null || !ToolVisualsClient.CONFIG.active(VisualModule.CLIENT_BADGE)
                || client.player.isSpectator() || client.player.isInvisible()) {
            scope = null;
            matched = Set.of();
            return;
        }
        var connection = client.getConnection();
        if (scope != null && scope.connection == connection && scope.world == client.level && scope.player == client.player) return;
        var address = ServerAddress.parseString(server.ip);
        String host = address.getHost().toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        scope = new Scope(connection, client.level, client.player,
                host + ':' + address.getPort() + '\n' + client.level.dimension().identifier());
        matched = Set.of();
    }

    static Snapshot snapshot(Minecraft client) {
        if (scope == null) return null;
        var listed = PlayerRoster.listedOnline(client);
        var candidates = new ArrayList<Player>();
        for (var player : client.level.players()) {
            if (listed.containsKey(player.getUUID()) && PublicCosmetics.visible(client, player.getUUID())) candidates.add(player);
        }
        candidates.sort(Comparator.comparingDouble(p -> p.distanceToSqr(client.player)));
        var observations = new HashMap<String, Peer>();
        String self = client.player.getUUID().toString();
        int selfId = client.player.getId();
        for (var player : candidates.subList(0, Math.min(LIMIT, candidates.size()))) {
            UUID uuid = player.getUUID();
            int entityId = player.getId();
            observations.put(tag(scope.namespace, self, selfId, uuid.toString(), entityId), new Peer(uuid, entityId));
        }
        return new Snapshot(scope, Map.copyOf(observations));
    }

    static String tag(String namespace, String self, int selfId, String other, int otherId) {
        boolean first = self.compareTo(other) < 0;
        String pair = first ? self + ':' + selfId + '\n' + other + ':' + otherId
                            : other + ':' + otherId + '\n' + self + ':' + selfId;
        String digest = ContentHash.sha256(("toolvisuals/nearby/1\n" + namespace + '\n' + pair).getBytes(StandardCharsets.UTF_8));
        return (first ? "0" : "1") + digest.substring(0, 32);
    }

    static void accept(Snapshot sent, List<String> confirmed) {
        if (sent == null || scope != sent.scope) return;
        var peers = new HashSet<Peer>();
        for (String tag : confirmed) {
            Peer peer = sent.observations.get(tag);
            if (peer != null) peers.add(peer);
        }
        matched = Set.copyOf(peers);
        matchedAt = System.nanoTime();
    }

    public static Set<UUID> visible(Minecraft client) {
        if (scope == null || scope.connection != client.getConnection() || scope.world != client.level
                || scope.player != client.player || System.nanoTime() - matchedAt >= MAX_AGE || matched.isEmpty()) return Set.of();
        var visible = new HashSet<UUID>();
        for (Peer peer : matched) {
            var player = client.level.getPlayerByUUID(peer.uuid);
            if (player != null && player.getId() == peer.entityId && PublicCosmetics.visible(client, peer.uuid)) visible.add(peer.uuid);
        }
        return visible;
    }
}
