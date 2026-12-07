package ru.he3hauka.toolvisuals.client.pvp;

import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.camera.FreeLook;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.replay.playback.ReplayScope;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.SMART_AIM;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.SMART_AIM_SIZE;

public final class SmartAim {
    private static final double MIN_ALIGNMENT = 0.87;
    private static final double[] HEIGHTS = {0.59, 0.76, 0.43, 0.26};
    private record Hint(Player target, double height) {}
    private record Marker(Player target, float x, float y, boolean attackReady) {}
    private static Hint hint;
    private static volatile Marker marker;

    private SmartAim() {}

    private static boolean enabled(Minecraft client) {
        return ToolVisualsClient.CONFIG.active(SMART_AIM) && client.level != null && client.player != null
                && client.player.isAlive() && !client.player.isSpectator() && client.gui.screen() == null
                && client.options.getCameraType().isFirstPerson() && !FreeLook.active() && !ReplayScope.active();
    }

    static boolean visiblePlayer(Minecraft client, Player other) {
        return other != client.player && other.level() == client.level && other.isAlive() && !other.isRemoved()
                && !other.isSpectator() && !other.isInvisibleTo(client.player) && !NoRender.hidesEntity(other);
    }

    public static void tick(Minecraft client) {
        hint = null;
        if (!enabled(client)) { marker = null; return; }
        Vec3 eye = client.player.getEyePosition(1), view = client.player.getViewVector(1);
        double reach = Math.clamp(client.player.entityInteractionRange(), 0, 6);
        double best = MIN_ALIGNMENT;
        int examined = 0;
        var area = AABB.ofSize(eye, reach * 2, reach * 2, reach * 2);
        for (var rival : client.level.getEntitiesOfClass(Player.class, area, player -> visiblePlayer(client, player))) {
            double alignment = rival.getBoundingBox().getCenter().subtract(eye).normalize().dot(view);
            if (alignment <= best) continue;
            if (++examined > 12) break;
            var bounds = rival.getBoundingBox();
            double height = chooseHeight(bounds, eye, view, reach, point -> clear(client, rival, eye, point));
            if (height < 0) continue;
            best = alignment;
            hint = new Hint(rival, height);
        }
        if (hint == null) marker = null;
    }

    public static double chooseHeight(AABB bounds, Vec3 eye, Vec3 direction, double reach, Predicate<Vec3> visible) {
        for (double height : HEIGHTS) {
            Vec3 point = surface(bounds, eye, height);
            if (point == null) continue;
            Vec3 delta = point.subtract(eye);
            if (delta.lengthSqr() <= reach * reach && delta.normalize().dot(direction) >= MIN_ALIGNMENT
                    && visible.test(point)) return height;
        }
        return -1;
    }

    private static Vec3 surface(AABB bounds, Vec3 eye, double height) {
        var center = bounds.getCenter();
        var body = new Vec3(center.x, bounds.minY + bounds.getYsize() * height, center.z);
        return bounds.contains(eye) ? body : bounds.clip(eye, body).orElse(null);
    }

    private static boolean clear(Minecraft client, Player target, Vec3 eye, Vec3 point) {
        if (client.level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player))
                .getType() != HitResult.Type.MISS) return false;
        var rayBounds = new AABB(eye, point).inflate(.15);
        for (var blocker : client.level.getEntities(client.player, rayBounds,
                entity -> entity != target && entity.isPickable() && !entity.isSpectator() && entity.isAlive())) {
            var box = blocker.getBoundingBox();
            if (box.contains(eye) || box.clip(eye, point).isPresent()) return false;
        }
        return true;
    }

    public static void extract(LevelRenderState state) {
        marker = null;
        var client = Minecraft.getInstance();
        var aim = hint;
        if (aim == null || !enabled(client) || !visiblePlayer(client, aim.target)) return;
        var camera = state.cameraRenderState;
        if (camera.projectionMatrix == null || camera.viewRotationMatrix == null) return;
        var player = aim.target;
        var bounds = player.getBoundingBox().move(player.getPosition(state.worldPartialTicks).subtract(player.position()));
        var point = surface(bounds, camera.pos, aim.height);
        double reach = Math.clamp(client.player.entityInteractionRange(), 0, 6);
        if (point == null || point.distanceToSqr(camera.pos) > reach * reach || !clear(client, player, camera.pos, point)) return;
        var offset = point.subtract(camera.pos);
        var clip = new Vector4f((float) offset.x, (float) offset.y, (float) offset.z, 1);
        camera.viewRotationMatrix.transform(clip);
        camera.projectionMatrix.transform(clip);
        if (!Float.isFinite(clip.w) || clip.w <= .01f) return;
        float x = clip.x / clip.w, y = clip.y / clip.w;
        if (!Float.isFinite(x) || !Float.isFinite(y) || Math.abs(x) > 1 || Math.abs(y) > 1) return;
        marker = new Marker(player, x * .5f + .5f, .5f - y * .5f, client.player.getAttackStrengthScale(0) >= 1);
    }

    public static void draw(GuiGraphicsExtractor graphics) {
        var client = Minecraft.getInstance();
        var current = marker;
        if (current == null || !enabled(client) || !visiblePlayer(client, current.target)) return;
        float scale = Math.clamp(client.getWindow().getHeight() / 720f, 1, 2) / client.getWindow().getGuiScale();
        float radius = ToolVisualsClient.CONFIG.number(SMART_AIM_SIZE) * scale * .5f;
        float x = graphics.guiWidth() * current.x, y = graphics.guiHeight() * current.y;
        UiPaint.rounded(graphics, x - radius - scale, y - radius - scale, (radius + scale) * 2,
                (radius + scale) * 2, radius + scale, 0xa0181421);
        UiPaint.rounded(graphics, x - radius, y - radius, radius * 2, radius * 2,
                radius, current.attackReady ? 0xffbda5ff : 0xffffe481);
    }
}
