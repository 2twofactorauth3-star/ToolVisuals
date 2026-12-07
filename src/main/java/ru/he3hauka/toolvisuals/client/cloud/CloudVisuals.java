package ru.he3hauka.toolvisuals.client.cloud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.Blaze3D;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import ru.he3hauka.toolvisuals.animation.Emote;
import ru.he3hauka.toolvisuals.animation.PairEmote;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.animation.EmotePose;
import ru.he3hauka.toolvisuals.client.localization.UiI18n;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.client.replay.ui.ReplayViewerScreen;
import ru.he3hauka.toolvisuals.cosmetic.cape.CapeAnimationPolicy;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class CloudVisuals {
    private static final ExecutorService ACCOUNT = Executors.newSingleThreadExecutor(task -> {
        var thread = new Thread(task, "ToolVisuals cloud account");
        thread.setDaemon(true);
        return thread;
    });
    private static VisualsIdentity identity;
    private static volatile VisualsIdentity pending;
    private static VisualsStream stream;
    private static Object level, connection;
    private static boolean busy;
    private static String status = "disconnected";
    private static UUID manualPeer;
    private static String manualRoom, manualSession, soloId, blockedPair, lastInvite;
    private static String activePair;
    private static double pairX, pairY, pairZ;
    private static OnlinePose localPose, remotePose;
    private record OnlinePose(UUID actor, Emote solo, PairEmote pair, boolean second, long start, long duration) {
        EmotePose at(long now) {
            double age = (now - start) / 50d;
            if (age < 0 || age * 50 >= duration) return null;
            return pair == null ? EmotePose.sample(solo, age) : EmotePose.samplePair(pair, age, second);
        }
    }

    private CloudVisuals() { }
    static Component text(String key, Object... args) { return UiI18n.tr("toolvisuals.cloud." + key, args); }
    static boolean signedIn() { return identity != null; }
    static boolean busy() { return busy; }
    static Component status() { return text(status); }

    static void signIn(Minecraft client) {
        if (busy || signedIn()) return;
        busy = true;
        status = "browser";
        String version = FabricLoader.getInstance().getModContainer("toolvisuals").orElseThrow().getMetadata().getVersion().getFriendlyString();
        String minecraft = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
        ACCOUNT.execute(() -> {
            try {
                var account = new VisualsIdentity();
                pending = account;
                account.authorize(uri -> client.execute(() -> Blaze3D.openUri(uri)), version, minecraft);
                client.execute(() -> {
                    identity = account;
                    stream = new VisualsStream(account);
                    level = connection = null;
                    busy = false;
                    status = "connected";
                });
            } catch (Exception failed) { client.execute(() -> { busy = false; status = "failed"; }); }
            finally { pending = null; }
        });
    }

    static void signOut(Minecraft client) {
        if (busy || identity == null) return;
        var account = identity;
        busy = true;
        ACCOUNT.execute(() -> {
            boolean revoked;
            try { account.signOut(); revoked = true; }
            catch (Exception unavailable) { revoked = false; }
            boolean confirmed = revoked;
            client.execute(() -> {
                disconnect();
                status = confirmed ? "disconnected" : "local_signout";
                busy = false;
            });
        });
    }

    static void publish(Minecraft client, boolean publish) {
        if (identity == null) { signIn(client); return; }
        if (busy) return;
        var selected = ToolVisualsClient.CAPES.selected();
        var settings = ToolVisualsClient.CONFIG;
        var design = publish && selected != null && settings.active(CAPES) && settings.flag(CAPE_SHARE) ? selected.design() : null;
        var look = settings.accessories();
        var accessory = publish && settings.active(COSMETICS) && settings.flag(COSMETIC_SHARE) && !look.empty() ? look : null;
        boolean badgeEnabled = settings.active(CLIENT_BADGE);
        var account = identity;
        busy = true;
        ACCOUNT.execute(() -> {
            String result;
            try {
                var profile = account.gameJson("GET", "/me/cosmetics", null);
                boolean badgeSupported = profile.getAsJsonObject("appearance").has("badge");
                if (publish && design == null && accessory == null && !(badgeSupported && badgeEnabled)) {
                    client.execute(() -> { status = "appearance_empty"; busy = false; });
                    return;
                }
                var bindings = new JsonArray();
                if (publish) {
                    for (var entry : account.gameJson("GET", "/me/bindings", null).getAsJsonArray("bindings")) {
                        var binding = entry.getAsJsonObject();
                        if ("active".equals(binding.get("status").getAsString())) bindings.add(binding.get("bindingId"));
                    }
                    if (bindings.isEmpty()) throw new IllegalStateException("No verified bindings");
                }
                var cape = CapeAnimationPolicy.limit(design);
                if (cape != null) account.upload("/capes/" + cape.hash, cape.animationBytes());
                var update = new JsonObject();
                update.addProperty("requestId", VisualsIdentity.random());
                update.add("profileRev", profile.get("profileRev"));
                update.add("appearance", publish ? new CloudAppearance(cape == null ? null : cape.hash, accessory,
                        badgeSupported ? badgeEnabled : null).write()
                        : profile.get("appearance"));
                update.add("publishedBindings", bindings);
                account.gameJson("PUT", "/me/cosmetics", update);
                result = publish ? "published" : "unpublished";
            } catch (Exception unavailable) { result = "publish_failed"; }
            String message = result;
            client.execute(() -> { status = message; busy = false; });
        });
    }

    public static void tick(Minecraft client) {
        boolean loaded = client.level != null && client.player != null && client.getConnection() != null
                && !ReplayScope.active() && !(client.gui.screen() instanceof ReplayViewerScreen);
        AnonymousActivity.report(client, loaded);
        if (stream == null) return;
        if (stream.expired()) { disconnect(); status = "expired"; return; }
        Object world = loaded ? client.level : null;
        Object handler = loaded ? client.getConnection() : null;
        boolean changed = level != world || connection != handler;
        if (changed) {
            manualPeer = null;
            manualRoom = manualSession = soloId = blockedPair = lastInvite = activePair = null;
            level = world;
            connection = handler;
        }
        stream.tick(loaded, changed);
        CloudSocial.update(identity, stream, loaded);
        ru.he3hauka.toolvisuals.client.friends.network.CloudFriendShare.tick(client);
        if (stream.takeError() != null) status = "command_failed";
        localPose = remotePose = null;
        if (!loaded || stream.room() == null) return;
        try { renderRoom(client); }
        catch (RuntimeException invalid) { localPose = remotePose = null; }
    }

    private static void renderRoom(Minecraft client) {
        var room = stream.room();
        var partner = partner(room);
        if (partner == null) return;
        var remoteId = actor(client, room, partner);
        long now = stream.serverNow();
        var invitation = room.get("invitation");
        if (invitation.isJsonObject()) {
            var value = invitation.getAsJsonObject();
            String id = value.get("invitationId").getAsString();
            if (remoteId != null && value.get("expiresAt").getAsLong() > now
                    && !identity.sessionId().equals(value.get("actor").getAsString()) && !id.equals(lastInvite)) {
                lastInvite = id;
                if (ToolVisualsClient.CONFIG.flag(EMOTE_INVITES)) {
                    ru.he3hauka.toolvisuals.client.player.ClientActions.notice("cloud.invite_notice");
                } else {
                    roomCommand(client, "emote.pair.answer", null, null, false);
                }
            }
        }
        var settings = ToolVisualsClient.CONFIG;
        if (!settings.active(ANIMATIONS) || !settings.flag(EMOTE_SYNC)) { stopEmote(); return; }
        var pairValue = room.get("pair");
        if (pairValue.isJsonObject()) {
            var pair = pairValue.getAsJsonObject();
            String id = pair.get("playbackId").getAsString();
            var target = remoteId == null ? null : client.level.getPlayerByUUID(remoteId);
            if (id.equals(blockedPair)) return;
            if (target == null || client.player.distanceToSqr(target) > 9 || !client.player.isAlive()
                    || client.player.isSpectator() || client.player.hurtTime > 0) { stopEmote(); return; }
            if (!id.equals(activePair)) {
                activePair = id;
                pairX = client.player.getX(); pairY = client.player.getY(); pairZ = client.player.getZ();
            } else if (client.player.distanceToSqr(pairX, pairY, pairZ) > .012) { stopEmote(); return; }
            var animation = PairEmote.byId(pair.get("emoteId").getAsInt());
            if (animation == null) return;
            boolean second = identity.sessionId().equals(pair.getAsJsonObject("roles").get("partner").getAsString());
            long start = pair.get("startedAt").getAsLong(), duration = pair.get("durationMs").getAsLong();
            localPose = new OnlinePose(client.player.getUUID(), null, animation, second, start, duration);
            remotePose = new OnlinePose(remoteId, null, animation, !second, start, duration);
            return;
        }
        activePair = null;
        if (remoteId == null) return;
        String session = partner.get("sessionId").getAsString();
        for (var entry : room.getAsJsonArray("solo")) {
            var solo = entry.getAsJsonObject();
            if (session.equals(solo.get("actor").getAsString())) {
                var emote = Emote.byId(solo.get("emoteId").getAsInt());
                if (emote == null) continue;
                remotePose = new OnlinePose(remoteId, emote, null, false,
                        solo.get("startedAt").getAsLong(), solo.get("durationMs").getAsLong());
            }
        }
    }

    public static EmotePose pose(UUID actor) {
        if (stream == null) return null;
        var value = localPose != null && localPose.actor().equals(actor) ? localPose : remotePose;
        return value != null && value.actor().equals(actor) ? value.at(stream.serverNow()) : null;
    }

    public static boolean roomActive() {
        return stream != null && stream.room() != null && stream.room().getAsJsonArray("participants").size() == 2;
    }

    public static void startSolo(Emote emote, boolean cancelOnMove) {
        if (!roomActive()) return;
        var command = VisualsStream.message("emote.solo.start");
        String id = VisualsIdentity.random();
        command.addProperty("playbackId", id);
        command.addProperty("emoteId", emote.id);
        command.addProperty("cancelOnMove", cancelOnMove);
        if (stream.command(command, true)) soloId = id;
    }

    public static void stopEmote() {
        if (!roomActive()) return;
        var pair = stream.room().get("pair");
        if (pair.isJsonObject()) {
            String id = pair.getAsJsonObject().get("playbackId").getAsString();
            if (!id.equals(blockedPair)) {
                var cancel = VisualsStream.message("emote.pair.cancel");
                cancel.addProperty("playbackId", id);
                stream.command(cancel, true);
                blockedPair = id;
            }
            localPose = remotePose = null;
        }
        if (soloId != null) {
            var stop = VisualsStream.message("emote.solo.stop");
            stop.addProperty("playbackId", soloId);
            stream.command(stop, true);
            soloId = null;
        }
    }

    static void roomCommand(Minecraft client, String type, String code, PairEmote emote, boolean accept) {
        if (identity == null) { signIn(client); return; }
        if (stream == null || !stream.online()) { status = "reconnecting"; return; }
        var room = stream.room();
        var command = VisualsStream.message(type);
        if (code != null) command.addProperty("joinCode", code);
        if (emote != null) command.addProperty("emoteId", emote.id);
        boolean needsPartner = type.startsWith("emote.");
        if (emote != null || accept) {
            var partner = partner(room);
            var id = partner == null ? null : actor(client, room, partner);
            var target = id == null || client.level == null ? null : client.level.getPlayerByUUID(id);
            if (target == null || client.player == null || client.player.distanceToSqr(target) > 9) {
                status = "select_partner"; return;
            }
        }
        if (type.equals("emote.pair.answer") || type.equals("emote.pair.cancel")) {
            if (room == null || !room.get("invitation").isJsonObject()) return;
            command.add("invitationId", room.getAsJsonObject("invitation").get("invitationId"));
            if (type.equals("emote.pair.answer")) command.addProperty("accept", accept);
        }
        if (!stream.command(command, needsPartner || type.equals("room.leave"))) status = "world_required";
        else status = "connected";
    }

    static String joinCode() { return stream == null ? null : stream.joinCode(); }
    static boolean inRoom() { return stream != null && stream.room() != null; }
    static boolean invitation(boolean incoming) {
        if (!inRoom() || incoming && !ToolVisualsClient.CONFIG.flag(EMOTE_INVITES)
                || !stream.room().get("invitation").isJsonObject()) return false;
        var value = stream.room().getAsJsonObject("invitation");
        return value.get("expiresAt").getAsLong() > stream.serverNow()
                && incoming != identity.sessionId().equals(value.get("actor").getAsString());
    }

    static void selectPeer(Minecraft client) {
        if (!inRoom() || client.level == null || client.player == null) return;
        var room = stream.room();
        var partner = partner(room);
        if (partner == null) return;
        var candidates = client.level.players().stream().filter(p -> PublicCosmetics.visible(client, p.getUUID()))
                .filter(p -> p.distanceToSqr(client.player) <= 144)
                .sorted(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(client.player))).toList();
        if (candidates.isEmpty()) { status = "select_partner"; return; }
        int previous = -1;
        for (int i = 0; i < candidates.size(); i++) if (candidates.get(i).getUUID().equals(manualPeer)) previous = i;
        manualPeer = candidates.get((previous + 1) % candidates.size()).getUUID();
        manualRoom = room.get("roomId").getAsString();
        manualSession = partner.get("sessionId").getAsString();
    }

    static Component peerName(Minecraft client) {
        if (!inRoom() || client.level == null) return text("no_partner");
        var room = stream.room();
        var partner = partner(room);
        UUID actor = partner == null ? null : actor(client, room, partner);
        var player = actor == null ? null : client.level.getPlayerByUUID(actor);
        return player == null ? text("no_partner") : text("partner", player.getName());
    }

    private static JsonObject partner(JsonObject room) {
        if (room == null) return null;
        for (var entry : room.getAsJsonArray("participants")) {
            var person = entry.getAsJsonObject();
            if (!identity.sessionId().equals(person.get("sessionId").getAsString())) return person;
        }
        return null;
    }

    private static UUID actor(Minecraft client, JsonObject room, JsonObject partner) {
        if (PublicCosmetics.supported(client)) {
            for (var entry : partner.getAsJsonArray("bindings")) {
                var binding = entry.getAsJsonObject();
                if ("realm:toolrise".equals(binding.get("namespace").getAsString())) {
                    UUID id = UUID.fromString(binding.get("gameUuid").getAsString());
                    return PublicCosmetics.visible(client, id) ? id : null;
                }
            }
        }
        return manualPeer != null && room.get("roomId").getAsString().equals(manualRoom)
                && partner.get("sessionId").getAsString().equals(manualSession)
                && PublicCosmetics.visible(client, manualPeer) ? manualPeer : null;
    }

    private static void disconnect() {
        CloudSocial.clear();
        ru.he3hauka.toolvisuals.client.friends.network.CloudFriendShare.tick(Minecraft.getInstance());
        if (stream != null) stream.close();
        stream = null;
        identity = null;
        localPose = remotePose = null;
    }

    public static void shutdown() {
        disconnect();
        CloudSocial.shutdown();
        var account = pending;
        if (account != null) account.closeCallback();
        ACCOUNT.shutdownNow();
    }
}
