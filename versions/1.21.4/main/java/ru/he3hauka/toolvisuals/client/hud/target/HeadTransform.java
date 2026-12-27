package ru.he3hauka.toolvisuals.client.hud.target;

import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

final class HeadTransform {
    static void apply(GuiGraphics g, float x, float y, float xx, float xy, float yx, float yy) {
        g.pose().last().pose().mul(new Matrix4f().m00(xx).m01(xy).m10(yx).m11(yy).m30(x).m31(y));
    }
}
