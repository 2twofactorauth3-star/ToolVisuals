package ru.he3hauka.toolvisuals.client.animation;

import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.animation.Emote;
import ru.he3hauka.toolvisuals.animation.PairEmote;
import ru.he3hauka.toolvisuals.animation.network.*;
import ru.he3hauka.toolvisuals.animation.protocol.PlaybackWire;
import ru.he3hauka.toolvisuals.animation.social.SocialProtocol;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.diagnostics.ModuleLog;
import ru.he3hauka.toolvisuals.client.replay.integration.ReplayLifecycle;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.client.social.SocialClient;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

import static ru.he3hauka.toolvisuals.client.animation.Emotes.*;

final class EmoteSessions {
    public static void initialize() {
        PlaybackClient.initialize();
        var c2s = PayloadTypeRegistry.serverboundPlay();
        var s2c = PayloadTypeRegistry.clientboundPlay();
        c2s.register(EmoteRequestPayload.TYPE, EmoteRequestPayload.CODEC);
        c2s.register(EmoteRequestPayload.EXTENDED_TYPE, EmoteRequestPayload.EXTENDED_CODEC);
        s2c.register(EmoteStatePayload.TYPE, EmoteStatePayload.CODEC);
        s2c.register(EmoteStatePayload.EXTENDED_TYPE, EmoteStatePayload.EXTENDED_CODEC);
        ClientPlayNetworking.registerGlobalReceiver(EmoteStatePayload.TYPE, (payload, context) -> receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(EmoteStatePayload.EXTENDED_TYPE, (payload, context) -> receive(payload));
        ReplayLifecycle.unload((entity, world) -> { TIMELINE.remove(entity.getUUID()); STAGING.remove(entity.getUUID()); PAIRS.remove(entity.getUUID()); PlaybackClient.unload(entity.getUUID()); });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            PlaybackClient.disconnect();
            sharing = false;
            ANCHORS.clear();
            TIMELINE.clear();
            STAGING.clear();
            PAIRS.clear();
            restoreCamera(client);
            level = null;
        });
    }

    public static void startPair(SocialProtocol.Started state) { startPair(state, state.age()); }
    private static void startPair(SocialProtocol.Started state, double age) {
        var client = Minecraft.getInstance();
        double clock = time(client);
        if (client.player == null || client.level == null || !ToolVisualsClient.CONFIG.active(ANIMATIONS)) return;
        if ((state.first().equals(client.player.getUUID()) || state.second().equals(client.player.getUUID())) && !ToolVisualsClient.CONFIG.flag(EMOTE_SYNC)) { SocialClient.cancel(); return; }
        var first = client.level.getPlayerByUUID(state.first());
        var second = client.level.getPlayerByUUID(state.second());
        if (first == null || second == null) return;
        boolean existing = PAIRS.values().stream().anyMatch(pair -> pair.id().equals(state.id()));
        if(!existing&&ModuleLog.active())ModuleLog.action(ANIMATIONS,"pair_started","emote="+state.emote().name());
        if (!existing) {
            clearPair(state.first(), clock);
            clearPair(state.second(), clock);
        }
        var stage = ANCHORS.computeIfAbsent(state.id(), id -> PairStage.between(state.emote(), first.position(), second.position(), first.getYRot()));
        for (var id : List.of(state.first(), state.second())) {
            var previous = PAIRS.get(id);
            if (previous != null && previous.id().equals(state.id()) && TIMELINE.current(id, clock) != null) continue;
            PAIRS.put(id, state);
            TIMELINE.startPair(id, state.emote(), id.equals(state.second()), clock, age);
            if (stage != null) {
                boolean secondRole = id.equals(state.second());
                var entity = secondRole ? second : first;
                STAGING.start(id, entity.position(), entity.yBodyRot, secondRole ? stage.second : stage.first,
                        secondRole ? stage.secondYaw : stage.firstYaw, clock, state.emote().animation.duration - age);
            }
        }
        if (state.first().equals(client.player.getUUID()) || state.second().equals(client.player.getUUID())) {
            sharing = false;
            startX = client.player.getX(); startY = client.player.getY(); startZ = client.player.getZ();
            camera(client);
        }
    }
    static void clearPair(UUID actor, double clock) {
        var pair = PAIRS.get(actor);
        if (pair == null) return;
        ANCHORS.remove(pair.id());
        for (var id : List.of(pair.first(), pair.second())) {
            if (PAIRS.get(id) != null && PAIRS.get(id).id().equals(pair.id())) { PAIRS.remove(id); TIMELINE.stop(id, clock); STAGING.stop(id, clock); }
        }
    }
    public static void stopPair(UUID nonce) {
        double clock = time(Minecraft.getInstance());
        for (var entry : List.copyOf(PAIRS.entrySet())) if (entry.getValue().id().equals(nonce)) clearPair(entry.getKey(), clock);
    }
    public static PairStagingTimeline.Frame staging(UUID actor, Vec3 actual, float originalYaw) {
        if(ReplayScope.active())return null;
        var client=Minecraft.getInstance();
        if(!ToolVisualsClient.CONFIG.active(ANIMATIONS)||client.player==null||!actor.equals(client.player.getUUID())&&!ToolVisualsClient.CONFIG.flag(EMOTE_OTHERS))return null;
        return STAGING.frame(actor, actual, originalYaw, time(client));
    }

    public static boolean receive(PlaybackWire.State state) {
        var client = Minecraft.getInstance();
        double clock = time(client);
        if(state.mode()==PlaybackWire.Mode.STOPPED){
            clearPair(state.actor(),clock);TIMELINE.stop(state.actor(),clock);
            if(client.player!=null&&state.actor().equals(client.player.getUUID()))sharing=false;
            return true;
        }
        if (client.player == null || client.level == null || !ToolVisualsClient.CONFIG.active(ANIMATIONS)) return false;
        boolean self = state.actor().equals(client.player.getUUID());
        if (state.mode() == PlaybackWire.Mode.PAIR) {
            var pair = state.pair();
            if (client.level.getPlayerByUUID(state.actor()) == null || client.level.getPlayerByUUID(pair.partner()) == null) return false;
            var first = pair.second() ? pair.partner() : state.actor();
            var second = pair.second() ? state.actor() : pair.partner();
            startPair(new SocialProtocol.Started(pair.id(), first, second, PairEmote.byId(state.emote()), state.ageMillis() / 50), state.ageMillis() / 50d);
        } else if (!self) {
            if (client.level.getPlayerByUUID(state.actor()) == null) return false;
            clearPair(state.actor(), clock);
            TIMELINE.start(state.actor(), Emote.byId(state.emote()), clock, state.ageMillis() / 50d);
        }
        return true;
    }

    private static void receive(EmoteStatePayload payload) {
        var client = Minecraft.getInstance();
        double clock = time(client);
        if (PlaybackClient.supported() || client.level == null || client.player == null || payload.player().equals(client.player.getUUID())) return;
        if (payload.emote() == -1 && PAIRS.containsKey(payload.player())) return;
        clearPair(payload.player(), clock);
        if (payload.emote() == -1) {
            TIMELINE.stop(payload.player(), clock);
            if (payload.player().equals(client.player.getUUID())) sharing = false;
            return;
        }
        if(!ToolVisualsClient.CONFIG.active(ANIMATIONS)||client.level.getPlayerByUUID(payload.player())==null)return;
        var emote = Emote.byId(payload.emote());
        if (emote == null || payload.age() < 0 || payload.age() >= emote.duration) return;
        boolean self = payload.player().equals(client.player.getUUID());
        var current = TIMELINE.current(payload.player(), clock);
        if (self && current != null && current.emote() == emote) return;
        TIMELINE.start(payload.player(), emote, clock, payload.age());
    }
}
