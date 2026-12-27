package ru.he3hauka.toolvisuals.client.crosshair;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;

public final class DynamicCrosshair {
    private static long lastFrame;
    private static long lastHit;
    private static int actorId;
    private static float spread;

    public static void hit(Player actor) {
        actorId = actor.getId();
        lastHit = System.nanoTime();
    }

    static float target(float cooldown, double movement, float draw) {
        double base = Math.max(1 - cooldown, Math.min(.8, movement * 2.4));
        if (draw >= 0) base = (1 - Math.clamp(draw, 0, 1)) * .9 + base * .1;
        return (float)Math.clamp(base, 0, 1);
    }

    static float smooth(float previous, float next, float speed, double elapsed) {
        if (elapsed < 0 || elapsed > .25) return next;
        return next + (previous - next) * (float)Math.exp(-speed * elapsed);
    }

    public static void draw(GuiGraphicsExtractor g, float x, float y, Player actor) {
        var config = ToolVisualsClient.CONFIG;
        if (!config.flag(CROSSHAIR_DYNAMIC)) {
            lastFrame = 0;
            CrosshairPainter.draw(g, x, y, 1, 1);
            return;
        }
        long now = System.nanoTime();
        double movement = config.flag(CROSSHAIR_MOVE) ? actor.getDeltaMovement().horizontalDistance() : 0;
        float partial = 0;
        float draw = config.flag(CROSSHAIR_BOW) && actor.isUsingItem() && actor.getUseItem().is(Items.BOW)
                ? actor.getTicksUsingItem(partial) / 20f : -1;
        float next = target(actor.getAttackStrengthScale(0), movement, draw);
        spread = smooth(spread, next, config.number(CROSSHAIR_SMOOTH), (now - lastFrame) * 1e-9);
        lastFrame = now;
        CrosshairPainter.draw(g, x, y, 1 - spread, 1);
        if (!config.flag(CROSSHAIR_HIT) || actorId != actor.getId() || lastHit == 0) return;
        float t = (now - lastHit) / 260_000_000f;
        if (t < 0 || t >= 1) return;
        int color = UiPaint.alpha(0xffff7581, (1 - t) * config.number(CROSSHAIR_OPACITY));
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate((float)Math.PI / 4);
        for (int i = 0; i < 4; i++) {
            UiPaint.rounded(g, 9 + t * 5, -1, 5, 2, 1, color);
            g.pose().rotate((float)Math.PI / 2);
        }
        g.pose().popMatrix();
    }
}
