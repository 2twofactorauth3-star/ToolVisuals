package ru.he3hauka.toolvisuals.client.effects;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.crosshair.DynamicCrosshair;
import ru.he3hauka.toolvisuals.client.player.FakePlayer;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class KillEffects {
    public static final int IMPACT = 100;
    public static final int END = IMPACT + 100;
    public record Burst(Vec3 center, Vec3 approach, long start, int style, StrikeEcho echo, StrikeWreckage wreckage) {
        public Burst(Vec3 center, Vec3 approach, long start, int style) {
            this(center, approach, start, style, null, null);
        }

        public int duration() {
            return style == 0 ? END : 42;
        }
    }
    private record Hit(UUID target, long tick) {}
    private static final LinkedHashMap<Integer, Hit> HITS = new LinkedHashMap<>();
    private static final List<Burst> ACTIVE = new ArrayList<>();
    private static Object world;
    private static Object player;
    private static long soundTick;
    private static long previousTick;

    private static boolean ready(Minecraft client) {
        boolean on = client.player != null && client.level != null && !ReplayScope.active()
                && ToolVisualsClient.CONFIG.active(KILL_EFFECTS);
        if (!on || client.level != world || client.player != player) {
            HITS.clear();
            ACTIVE.clear();
            world = client.level;
            player = client.player;
            soundTick = Long.MIN_VALUE;
            previousTick = Long.MIN_VALUE;
        }
        return on;
    }

    public static void damage(ClientboundDamageEventPacket packet) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null || ReplayScope.active()) return;
        boolean on = ready(client);
        if (!on && !ToolVisualsClient.CONFIG.active(CROSSHAIR)) return;
        if (!(client.level.getEntity(packet.entityId()) instanceof LivingEntity target) || target == client.player) return;
        HITS.remove(target.getId());
        if (packet.getSource(client.level).getEntity() != client.player || target.isInvisibleTo(client.player)
                || NoRender.hidesEntity(target)) return;
        if (ToolVisualsClient.CONFIG.active(CROSSHAIR)) DynamicCrosshair.hit(client.player);
        if (on && target instanceof Player victim && !FakePlayer.owns(victim)) {
            HITS.put(target.getId(), new Hit(target.getUUID(), client.level.getGameTime()));
            if (HITS.size() > 64) HITS.pollFirstEntry();
        }
    }

    public static void death(ClientboundEntityEventPacket packet) {
        var client = Minecraft.getInstance();
        if (packet.getEventId() != 3 || !ready(client) || !(packet.getEntity(client.level) instanceof Player victim)) return;
        var hit = HITS.remove(victim.getId());
        long now = client.level.getGameTime();
        if (hit == null || !victim.getUUID().equals(hit.target) || now < hit.tick || now - hit.tick > 60
                || victim == client.player || victim.isSpectator() || victim.isInvisibleTo(client.player)
                || NoRender.hidesEntity(victim) || victim.distanceToSqr(client.player) > 96 * 96) return;
        Vec3 center = victim.position().add(0, .85, 0);
        Vec3 away = victim.position().subtract(client.player.position());
        Vec3 forward = new Vec3(away.x, 0, away.z).normalize();
        if (forward.lengthSqr() < .1) forward = new Vec3(0, 0, 1);
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        var approach = StrikeModel.approach(forward, side, victim.getId());
        int style = (int)ToolVisualsClient.CONFIG.value(KILL_STYLE);
        var burst = new Burst(center, approach, now, style, style == 0 ? StrikeEcho.capture(victim) : null, null);
        if (ACTIVE.size() == 6) ACTIVE.removeFirst();
        ACTIVE.add(burst);
        if (burst.style == 0) {
            StrikeEngine.play(client, burst, false);
            return;
        }
        SoundEvent sound = switch (burst.style) {
            case 1 -> SoundEvents.LIGHTNING_BOLT_THUNDER;
            case 4 -> SoundEvents.BEACON_DEACTIVATE;
            default -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
        sound(client, center, sound, 1);
    }

    static void tick(Minecraft client) {
        if (!ready(client) || client.isPaused()) return;
        long time = client.level.getGameTime();
        HITS.values().removeIf(hit -> time - hit.tick > 60 || time < hit.tick);
        ACTIVE.removeIf(burst -> time - burst.start >= burst.duration() || time < burst.start);
        for (int i = 0; i < ACTIVE.size(); i++) {
            var burst = ACTIVE.get(i);
            if (burst.style != 0) continue;
            long impact = burst.start + IMPACT;
            if (time < impact) continue;
            var site = StrikeWreckage.update(client, burst, (int)(time - impact));
            ACTIVE.set(i, new Burst(burst.center, burst.approach, burst.start, 0, null, site));
            if (previousTick < impact && time >= impact && time < impact + 5 && soundTick != time) {
                soundTick = time;
                StrikeEngine.play(client, burst, true);
            }
        }
        previousTick = time;
    }

    public static boolean hasEcho(int entity) {
        for (var burst : ACTIVE) {
            if (burst.echo != null && burst.echo.id() == entity) return true;
        }
        return false;
    }

    static boolean playing(Burst burst) {
        for (Burst current : ACTIVE) {
            if (current.center == burst.center && current.start == burst.start) return true;
        }
        return false;
    }

    private static void sound(Minecraft client, Vec3 at, SoundEvent sound, float pitch) {
        var config = ToolVisualsClient.CONFIG;
        if (!config.flag(KILL_SOUND) || config.value(KILL_VOLUME) == 0 || soundTick == client.level.getGameTime()) return;
        soundTick = client.level.getGameTime();
        client.level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, config.number(KILL_VOLUME), pitch, false);
    }

    public static List<Burst> snapshot() {
        return List.copyOf(ACTIVE);
    }
}
