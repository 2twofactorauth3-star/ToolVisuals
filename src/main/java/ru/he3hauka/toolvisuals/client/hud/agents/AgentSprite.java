package ru.he3hauka.toolvisuals.client.hud.agents;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;

public final class AgentSprite {
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath("toolvisuals", "textures/gui/agents.png");
    private static final int INK = 0xff14182a;

    public static void badge(GuiGraphicsExtractor g, AgentSkin skin, float x, float y, float side, float opacity) {
        int id = skin.ordinal();
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(side / 64, side / 64);
        g.blit(RenderPipelines.GUI_TEXTURED, ATLAS, 0, 0, id % 4 * 64, id / 4 * 64,
                64, 64, 256, 256, UiPaint.alpha(0xffffffff, opacity));
        g.pose().popMatrix();
    }

    static void draw(GuiGraphicsExtractor g, AgentSkin skin, AgentRoute.Motion motion, float direction, int member, boolean below) {
        int light = skin.accent;
        double phase = motion.time() * 10 + member * 1.57;
        float stride = motion.asleep() ? 0 : (float)Math.sin(phase);
        float bounce = -.65f * Math.abs(stride);
        float rest = motion.asleep() ? 1.8f + .35f * (float)Math.sin(motion.seconds() * 2) : 0;
        if (!below) UiPaint.rounded(g, -5, 14.6f, 10, 1.4f, .7f, 0x55000000);
        for (int side = -1; side <= 1; side += 2) {
            float x = side * (1.95f + stride * 1.15f);
            float lift = Math.max(0, side * stride);
            UiPaint.rounded(g, x - 1.65f, 12.5f - lift, 3.3f, 3, 1, INK);
            UiPaint.rounded(g, x - 1.15f + direction * .22f, 13.5f - lift, 2.3f, 1.5f, .65f, light);
        }
        if (below) {
            for (int side = -1; side <= 1; side += 2) {
                float reach = Math.max(0, side * stride) * 1.4f;
                UiPaint.rounded(g, side * 4.85f - 1, reach, 2, 6, 1, INK);
                UiPaint.rounded(g, side * 4.85f - 1.4f, reach, 2.8f, 2.3f, 1, light);
            }
        }
        g.pose().translate(0, bounce);
        UiPaint.rounded(g, -4, 9.8f, 8, 4.1f, 1.7f, INK);
        float blink = motion.asleep() || motion.time() % 3.5 < .12 ? .4f : 1.4f;
        for (int side = -1; side <= 1; side += 2) {
            float x = side * 1.4f + direction * .45f;
            UiPaint.rounded(g, x - .55f, 12.44f - blink / 2, 1.1f, blink, .36f, light);
            if (below) continue;
            float hand = motion.cheering() ? 5.2f : 10.4f + stride * side * direction;
            UiPaint.rounded(g, side * 5.38f - 1.4f, hand, 2.8f, motion.cheering() ? 6.6f : 2.65f, 1.15f, light);
        }
        badge(g, skin, -5.58f, .68f + rest, 11.16f, 1);
        if (motion.cheering()) {
            for (int i = 0; i < 6; i++) {
                float px = i % 2 == 0 ? 5.85f : -7;
                float y = 5 + (float)Math.sin(motion.seconds() * 6 + i) * 4;
                UiPaint.rounded(g, px, y, 1.15f, 1.15f, .4f, i % 3 == 0 ? 0xffffce62 : light);
            }
        } else if (motion.asleep()) {
            float y = .75f + .55f * (1 + (float)Math.sin(motion.seconds() * 2));
            UiPaint.rounded(g, 3, y, 3.7f, .8f, .38f, light);
            for (int i = 1; i < 4; i++) UiPaint.rounded(g, 5.8f - i * .72f, y + i * .6f, 1.15f, .85f, .34f, light);
            UiPaint.rounded(g, 3, y + 2.4f, 3.7f, .8f, .38f, light);
        }
    }
}
