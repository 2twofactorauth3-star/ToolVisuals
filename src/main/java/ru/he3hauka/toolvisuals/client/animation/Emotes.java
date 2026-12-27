package ru.he3hauka.toolvisuals.client.animation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.animation.Emote;
import ru.he3hauka.toolvisuals.animation.network.*;
import ru.he3hauka.toolvisuals.animation.protocol.PlaybackReplica.StopReason;
import ru.he3hauka.toolvisuals.animation.protocol.PlaybackWire;
import ru.he3hauka.toolvisuals.animation.social.SocialProtocol;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.animation.ui.EmoteWheelScreen;
import ru.he3hauka.toolvisuals.client.camera.CameraLeases;
import ru.he3hauka.toolvisuals.client.camera.ClientCamera;
import ru.he3hauka.toolvisuals.client.diagnostics.ModuleLog;
import ru.he3hauka.toolvisuals.client.player.ClientActions;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;
import ru.he3hauka.toolvisuals.client.social.SocialClient;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class Emotes {
    static final EmoteTimeline TIMELINE = new EmoteTimeline();
    static final EmoteClock CLOCK = new EmoteClock();
    static final PairStagingTimeline STAGING = new PairStagingTimeline();
    static Object level;
    private static Object localPlayer;
    static final Map<UUID, PairStage> ANCHORS = new HashMap<>();
    static double startX, startY, startZ;
    private static double lastStart = Double.NEGATIVE_INFINITY;
    static boolean sharing;
    private static boolean synchronizedSetting=true;
    static final Map<UUID, SocialProtocol.Started> PAIRS = new HashMap<>();

    public static void initialize() {
        EmoteSessions.initialize();
    }

    private static void scope(Minecraft client) {
        if (level == client.level && localPlayer == client.player) return;
        localPlayer = client.player;
        TIMELINE.protect(client.player==null?null:client.player.getUUID());
        ANCHORS.clear();
        restoreCamera(client);
        TIMELINE.clear();
        STAGING.clear();
        PAIRS.clear();
        CLOCK.reset(System.nanoTime());
        level = client.level;
        lastStart = Double.NEGATIVE_INFINITY;
        sharing = false;
        synchronizedSetting=ToolVisualsClient.CONFIG.flag(EMOTE_SYNC);
    }

    static double time(Minecraft client) {
        scope(client);
        return CLOCK.sample(System.nanoTime(), client.isPaused());
    }

    public static void start(Emote emote) {
        start(emote, null);
    }

    public static boolean startCustom(DanceClip clip) {
        return start(null, clip);
    }

    private static boolean start(Emote emote, DanceClip clip) {
        var client = Minecraft.getInstance();
        double clock = time(client);
        if ((emote == null && clip == null) || ReplayScope.active() || client.player == null || client.level == null || !ToolVisualsClient.CONFIG.active(ANIMATIONS)) return false;
        var player = client.player;
        if (!player.isAlive() || player.isSpectator() || player.isSleeping() || player.isFallFlying() || player.isPassenger() || player.hurtTime > 0) {
            ClientActions.notice("emotes.unavailable");
            return false;
        }
        if (clock - lastStart < 10) return false;
        SocialClient.withdraw();
        if (PAIRS.containsKey(player.getUUID())) { SocialClient.cancel(); EmoteSessions.clearPair(player.getUUID(), clock); }
        boolean cloud = clip == null && ToolVisualsClient.CONFIG.flag(EMOTE_SYNC) && ru.he3hauka.toolvisuals.client.cloud.CloudVisuals.roomActive();
        lastStart = clock;
        if (clip == null) TIMELINE.start(player.getUUID(), emote, clock, 0);
        else {
            if (sharing) ru.he3hauka.toolvisuals.client.cloud.CloudVisuals.stopEmote();
            TIMELINE.startCustom(player.getUUID(), clip, clock);
        }
        if(emote != null && ModuleLog.active())ModuleLog.action(ANIMATIONS,"solo_started","emote_id="+emote.id+" synchronized="+cloud);
        startX = player.getX();
        startY = player.getY();
        startZ = player.getZ();
        camera(client);
        sharing = cloud;
        if (cloud) ru.he3hauka.toolvisuals.client.cloud.CloudVisuals.startSolo(emote, ToolVisualsClient.CONFIG.flag(EMOTE_CANCEL_MOVING));
        return true;
    }

    public static void stop(boolean notify) {
        var client = Minecraft.getInstance();
        stop(client, time(client), notify,StopReason.USER);
    }

    private static void stop(Minecraft client, double clock, boolean notify,StopReason reason) {
        if(ModuleLog.active()&&client.player!=null&&TIMELINE.current(client.player.getUUID(),clock)!=null)ModuleLog.action(ANIMATIONS,"stopped","reason="+reason);
        if (client.player != null && PAIRS.containsKey(client.player.getUUID())) {
            EmoteSessions.clearPair(client.player.getUUID(), clock);
        }
        if (client.player != null) TIMELINE.stop(client.player.getUUID(), clock);
        if (notify) {
            PlaybackClient.stop(reason);
            ru.he3hauka.toolvisuals.client.cloud.CloudVisuals.stopEmote();
        }
        sharing = false;
        if (client.player == null || TIMELINE.pose(client.player.getUUID(), clock) == null) restoreCamera(client);
    }

    static void camera(Minecraft client) {
        if (ToolVisualsClient.CONFIG.flag(EMOTE_THIRD_PERSON)) ClientCamera.emote(client);
    }
    static void restoreCamera(Minecraft client) {
        ClientCamera.release(client, CameraLeases.Owner.EMOTE);
    }
    public static void resetPlayback() {
        var client = Minecraft.getInstance();
        TIMELINE.clear(); STAGING.clear(); PAIRS.clear(); ANCHORS.clear(); sharing = false;
        restoreCamera(client);
    }

    public static void tick(Minecraft client) {
        PlaybackClient.tick(client);
        ClientCamera.update(client);
        double clock = time(client);
        boolean enabled = ToolVisualsClient.CONFIG.active(ANIMATIONS);
        boolean synchronize=ToolVisualsClient.CONFIG.flag(EMOTE_SYNC);
        if(synchronizedSetting&&!synchronize){
            PlaybackClient.unsynchronize();sharing=false;
            if(client.player!=null)EmoteSessions.clearPair(client.player.getUUID(),clock);
        }
        synchronizedSetting=synchronize;
        boolean usable = enabled && client.player != null && client.level != null && client.gui.overlay() == null && client.isWindowActive();
        while (ToolVisualsClient.emoteKey.consumeClick()) if (usable && client.gui.screen() == null) {
            KeyMapping.releaseAll();
            client.gui.setScreen(new EmoteWheelScreen(null));
        }
        if (!enabled || client.player == null || client.level == null) {
            stop(client, clock, true,StopReason.DISABLED);
            TIMELINE.clear();
            STAGING.clear();
            PAIRS.clear();
            restoreCamera(client);
            return;
        }
        var local = TIMELINE.current(client.player.getUUID(), clock);
        if (local != null) {
            double dx = client.player.getX() - startX, dy = client.player.getY() - startY, dz = client.player.getZ() - startZ;
            if (!client.player.isAlive() || client.player.hurtTime > 0 || client.player.isSwinging() || client.player.isSleeping()
                    || client.player.isPassenger() || client.player.isFallFlying()
                    || (ToolVisualsClient.CONFIG.flag(EMOTE_CANCEL_MOVING) || PAIRS.containsKey(client.player.getUUID())) && dx * dx + dy * dy + dz * dz > .012) stop(client, clock, true,StopReason.INTERRUPTED);
        } else if (sharing || PAIRS.containsKey(client.player.getUUID())) stop(client, clock, true,StopReason.COMPLETED);
        TIMELINE.expire(clock);
        STAGING.expire(clock);
        PAIRS.entrySet().removeIf(entry -> TIMELINE.current(entry.getKey(), clock) == null);
        ANCHORS.keySet().removeIf(id -> PAIRS.values().stream().noneMatch(pair -> pair.id().equals(id)));
        if (TIMELINE.pose(client.player.getUUID(), clock) == null) restoreCamera(client);
    }

    public static EmotePose pose(UUID player) {
        if(ReplayScope.active())return null;
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null || !ToolVisualsClient.CONFIG.active(ANIMATIONS)) return null;
        if (!player.equals(client.player.getUUID()) && !ToolVisualsClient.CONFIG.flag(EMOTE_OTHERS)) return null;
        double clock = time(client);
        var track = TIMELINE.current(player, clock);
        if (track != null && track.clip() != null) return TIMELINE.pose(player, clock);
        var cloud = ru.he3hauka.toolvisuals.client.cloud.CloudVisuals.pose(player);
        if (cloud != null) return cloud;
        return TIMELINE.pose(player, clock);
    }

    public static void startPair(SocialProtocol.Started state) {
        EmoteSessions.startPair(state);
    }

    public static void stopPair(UUID nonce) {
        EmoteSessions.stopPair(nonce);
    }

    public static PairStagingTimeline.Frame staging(UUID actor, Vec3 actual, float originalYaw) {
        return EmoteSessions.staging(actor, actual, originalYaw);
    }

    public static boolean receive(PlaybackWire.State state) {
        return EmoteSessions.receive(state);
    }
}
