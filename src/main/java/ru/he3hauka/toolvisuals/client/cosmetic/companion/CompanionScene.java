package ru.he3hauka.toolvisuals.client.cosmetic.companion;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.effects.EffectGeometry;
import ru.he3hauka.toolvisuals.client.optimization.MassPvp;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.COSMETICS;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public record CompanionScene(Vec3 center, double time, int pet, Vec3 offset, float scale, double yaw,
                             double pace, int coat, int aura, double radius, double speed, int count, int tint) {
    private static Object owner;
    private static Vec3 location;
    private static double last;
    private static int previous;

    public static void clear() {
        owner = null;
        location = null;
    }

    public static CompanionScene capture(Minecraft client, float partial, double tick) {
        var config = ToolVisualsClient.CONFIG;
        var player = client.player;
        int pet = (int)config.value(PET_TYPE);
        int aura = (int)config.value(AURA_STYLE);
        if (pet == 0 && aura == 0 || !config.active(COSMETICS) || !config.flag(COSMETIC_SELF)
                || player == null || client.level == null || !player.isAlive() || player.isInvisible()
                || player.isSpectator() || ReplayScope.active() || NoRender.hidesEntity(player)
                || client.options.getCameraType().isFirstPerson()) {
            clear();
            return null;
        }
        Vec3 center = player.getPosition(partial);
        if (ru.he3hauka.toolvisuals.client.optimization.frame.FramePolicy.idle()) {
            clear();
            return null;
        }
        double time = tick / 20;
        double yaw = Math.toRadians(player.getYRot());
        double pace = Math.min(1, player.getDeltaMovement().horizontalDistance() * 5);
        double size = config.number(PET_SIZE);
        Vec3 target = center.add(destination(pet, time, yaw, pace));
        if (pet == 2 || pet == 6) {
            var hit = client.level.clip(new ClipContext(target.add(0, 1, 0), target.add(0, -2, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            double floor = hit.getType() == HitResult.Type.MISS ? center.y : hit.getLocation().y;
            target = new Vec3(target.x, floor + .20 * size + target.y - center.y, target.z);
        }
        if (owner != player || pet != previous || time < last || time - last > .5) location = null;
        owner = player;
        previous = pet;
        location = follow(location, target, time - last);
        last = time;
        Vec3 offset = location.subtract(center);
        double facing = Math.atan2(-offset.x, -offset.z);
        double turn = facing + Math.atan2(Math.sin(-yaw - facing), Math.cos(-yaw - facing)) * pace;
        int count = (int)config.value(AURA_DENSITY);
        if (ru.he3hauka.toolvisuals.client.optimization.frame.FramePolicy.enabled(OPT_SMART_COSMETICS)
                && client.level.players().size() > 12) count = Math.max(1, count / 2);
        return new CompanionScene(center, time, pet, offset, (float)size, turn, pace, config.color(PET_COLOR),
                aura, config.value(AURA_RADIUS), config.value(AURA_SPEED), MassPvp.active() ? Math.min(16, count) : count,
                config.color(AURA_COLOR));
    }

    static Vec3 follow(Vec3 from, Vec3 target, double dt) {
        if (from == null || from.distanceToSqr(target) > 16) return target;
        return from.lerp(target, 1 - Math.exp(-8 * Math.max(0, dt)));
    }

    static Vec3 destination(int type, double t, double yaw, double pace) {
        double arc = switch (type) {
            case 1 -> .46 * Math.sin(t * 1.65);
            case 3 -> t * .65;
            case 5 -> .34 * Math.sin(3 * t);
            case 6 -> .19 * Math.cos(4 * t);
            default -> 0;
        };
        double angle = .94 - yaw + arc;
        double r = 1.04 + .36 * pace + (type == 5 ? .2 * Math.cos(t * 3) : 0);
        double y = switch (type) {
            case 1 -> 1.43 + .19 * Math.sin(3 * t);
            case 2 -> .048 * pace * Math.abs(Math.sin(t * 9));
            case 3 -> 1.28 + .24 * Math.sin(t * 2.4);
            case 4 -> 1.47 + .065 * Math.cos(t * 4);
            case 5 -> 1.32 + .18 * Math.sin(6 * t);
            case 6 -> (.09 + .12 * pace) * Math.max(0, Math.sin(t * 7));
            default -> 0;
        };
        return new Vec3(-r * Math.sin(angle), y, -r * Math.cos(angle));
    }

    public void solid(EffectGeometry.Frame frame, EffectGeometry.VertexSink sink) {
        if (pet != 0) PetModel.render(this, center.subtract(frame.camera()).add(offset), sink);
    }

    public void particles(EffectGeometry.Frame frame, EffectGeometry.VertexSink sink) {
        if (aura != 0) AuraParticles.draw(this, frame, sink);
    }
}
