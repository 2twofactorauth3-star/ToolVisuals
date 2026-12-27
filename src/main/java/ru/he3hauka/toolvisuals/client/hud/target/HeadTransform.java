package ru.he3hauka.toolvisuals.client.hud.target;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2f;

final class HeadTransform {
    static void apply(GuiGraphicsExtractor g, float x, float y, float xx, float xy, float yx, float yy) {
        g.pose().mul(new Matrix3x2f(xx, xy, yx, yy, x, y));
    }
}
