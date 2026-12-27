package ru.he3hauka.toolvisuals.client.effects;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

record StrikeWreckage(StrikeAsh ash, List<Fragment> parts, int tick) {
    interface Collision {
        Contact trace(Vec3 from, Vec3 to);
    }

    record Contact(Vec3 point, Vec3 normal) {}
    record Fragment(int id, Vec3 previous, Vec3 position, Vec3 velocity, double roll, double spin, int hits) {
        Fragment advance(Collision scene) {
            Vec3 v = velocity.scale(.978).add(0, -.018, 0);
            Vec3 next = position.add(v);
            var hit = scene.trace(position, next);
            if (hit == null) return new Fragment(id, position, next, v, roll + spin, spin, hits);
            Vec3 n = hit.normal;
            Vec3 speed = n.scale(v.dot(n));
            Vec3 bounce = v.subtract(speed).scale(.57).subtract(speed.scale(.34));
            double turn = -spin * .47;
            if (n.y > .9 && bounce.y < .038) {
                bounce = Vec3.ZERO;
                turn = 0;
            }
            double angle = turn == 0 ? Math.rint(roll / Math.PI) * Math.PI : roll + spin;
            return new Fragment(id, position, hit.point.add(n.scale(.009)), bounce, angle, turn, hits + 1);
        }
    }

    static StrikeWreckage update(Minecraft client, KillEffects.Burst burst, int age) {
        var current = burst.wreckage();
        if (current != null && current.tick == age) return current;
        Vec3 center = burst.center();
        var ash = current == null || age / 8 != current.tick / 8
                ? StrikeAsh.capture(client.level, center) : current.ash;
        if (current == null) {
            boolean crowded = ru.he3hauka.toolvisuals.client.optimization.MassPvp.active();
            current = scatter(ash, burst.approach(), crowded ? 16 : 36);
        }
        return current.advance(ash, age, (from, to) -> {
            var hit = client.level.clip(new ClipContext(center.add(from), center.add(to), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, client.player));
            if (hit.getType() == HitResult.Type.MISS) return null;
            var direction = hit.getDirection();
            Vec3 n = new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
            return new Contact(hit.getLocation().subtract(center), n);
        });
    }

    static StrikeWreckage scatter(StrikeAsh ash, Vec3 approach, int count) {
        var parts = new ArrayList<Fragment>();
        Vec3 axis = new Vec3(approach.x, 0, approach.z).normalize();
        Vec3 across = new Vec3(-axis.z, 0, axis.x);
        for (int i = 0; i < count; i++) {
            double theta = 1.34 + i * 2.4;
            double radius = i < 2 ? .98 : i < 6 ? .43 : .15;
            var origin = axis.scale(radius * 1.44).add(across.scale(radius * Math.signum(Math.sin(theta))));
            double speed = .128 + .021 * (i * 3 % 9) + .008 * (i % 4);
            var v = axis.scale(speed * Math.cos(theta) - .069).add(across.scale(speed * Math.sin(theta)));
            v = v.add(0, .145 + .023 * ((i * 7 + 4) % 10), 0);
            double spin = (.22 + (i % 6) * .083) * (i % 2 == 0 ? 1 : -1);
            parts.add(new Fragment(i, origin, origin, v, .12, spin, 0));
        }
        return new StrikeWreckage(ash, List.copyOf(parts), -1);
    }

    StrikeWreckage advance(StrikeAsh surface, int age, Collision scene) {
        var next = new ArrayList<Fragment>();
        for (var part : parts) {
            var moving = part;
            for (int i = tick; i < age && moving.position.y > -5; i++) moving = moving.advance(scene);
            if (moving.position.y > -5) next.add(moving);
        }
        return new StrikeWreckage(surface, List.copyOf(next), age);
    }
}
