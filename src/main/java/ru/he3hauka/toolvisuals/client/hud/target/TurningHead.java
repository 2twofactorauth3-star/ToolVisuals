package ru.he3hauka.toolvisuals.client.hud.target;

import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

final class TurningHead {
    private static UUID actor;
    private static double last;
    private static double yaw;
    private static double pitch;
    private static double kick;

    static void draw(GuiGraphicsExtractor g, AbstractClientPlayer player, Identifier skin,
                     float x, float y, float size, int tint, boolean hat) {
        double now = System.nanoTime() * 1e-9;
        double dt = now - last;
        if (!player.getUUID().equals(actor) || dt > .4 || dt < 0) {
            actor = player.getUUID();
            yaw = .16;
            pitch = .17;
            kick = 0;
            dt = 0;
        }
        last = now;
        double blend = -Math.expm1(-dt * 8);
        double turn = Math.sin(Math.toRadians(player.getYHeadRot() - player.yBodyRot));
        yaw += (.42 * turn + .24 * Math.sin(now * 1.65) - yaw) * blend;
        pitch += (.19 + .12 * Math.sin(Math.toRadians(player.getXRot())) - pitch) * blend;
        kick = Math.max(kick * Math.exp(-dt * 10), Math.clamp(player.hurtTime * .1, 0, 1));
        var cube = project(yaw + kick * .26, pitch + kick * .14, size * (1 - .09 * kick));
        float dx = x + size / 2 - (cube.xx + cube.zx) / 2;
        float dy = y + size / 2 - (cube.xy + cube.yy + cube.zy) / 2;
        int shade = tint & 0xff000000 | 0xff0000 | (int)(255 - 86 * kick) * 257;
        for (int layer = 0; layer <= (hat ? 32 : 0); layer += 32) {
            face(g, skin, layer + 8, 0, dx + cube.zx, dy + cube.zy,
                    cube.xx, cube.xy, -cube.zx, -cube.zy, shade);
            if (cube.zx > .02f) {
                face(g, skin, layer + 16, 8, dx + cube.xx, dy + cube.xy,
                        cube.zx, cube.zy, 0, cube.yy, shade);
            } else if (cube.zx < -.02f) {
                face(g, skin, layer, 8, dx + cube.zx, dy + cube.zy,
                        -cube.zx, -cube.zy, 0, cube.yy, shade);
            }
            face(g, skin, layer + 8, 8, dx, dy, cube.xx, cube.xy, 0, cube.yy, shade);
        }
    }

    record Projection(float xx, float xy, float yy, float zx, float zy) {}

    static Projection project(double yaw, double pitch, double size) {
        double a = Math.cos(yaw);
        double b = Math.sin(yaw);
        double h = Math.sin(pitch);
        double w = Math.cos(pitch);
        double side = size / Math.max(a + Math.abs(b), w + h * (Math.abs(b) + a));
        return new Projection((float)(a * side), (float)(b * h * side), (float)(w * side),
                (float)(b * side), (float)(-a * h * side));
    }

    private static void face(GuiGraphicsExtractor g, Identifier texture, int u, int v, float x, float y,
                             float xx, float xy, float yx, float yy, int color) {
        g.pose().pushMatrix();
        HeadTransform.apply(g, x, y, xx / 8, xy / 8, yx / 8, yy / 8);
        g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, u, v, 8, 8, 64, 64, color);
        g.pose().popMatrix();
    }
}
