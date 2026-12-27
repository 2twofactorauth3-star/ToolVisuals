package ru.he3hauka.toolvisuals.mixin.gui;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Vector2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.gui.module.VisualsScreen;
import ru.he3hauka.toolvisuals.client.gui.render.UiPaint;
import ru.he3hauka.toolvisuals.client.gui.surface.UiPalette;
import ru.he3hauka.toolvisuals.client.hud.layout.HudMask;

@Mixin(VisualsScreen.class)
abstract class GlassMenuMixin {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lru/he3hauka/toolvisuals/client/gui/render/UiPaint;rounded(Lnet/minecraft/client/gui/GuiGraphicsExtractor;FFFFFI)V"))
    private void toolvisuals$glass(GuiGraphicsExtractor g, float x, float y, float w, float h,
                                   float radius, int color, Operation<Void> original) {
        var config = ToolVisualsClient.CONFIG;
        if (!config.menuAppearance().glass() || radius != 13 && radius != 12 && radius != 9) {
            original.call(g, x, y, w, h, radius, color);
            return;
        }
        float opacity = (color >>> 24) / 255f;
        if (radius == 13) {
            original.call(g, x, y, w, h, radius, UiPaint.alpha(0xffe6edff, .16f * opacity));
            return;
        }
        original.call(g, x, y, w, h, radius, UiPaint.alpha(color, radius == 9 ? .52f : .76f));
        if (radius != 12 || opacity < .04f) return;
        var point = g.pose().transformPosition(x, y, new Vector2f());
        float scale = g.pose().m00();
        HudMask.add(point.x, point.y, w * scale, h * scale, radius * scale, 3, g.guiWidth(), g.guiHeight());
        var palette = new UiPalette(config.lightTheme() ? 1 : 0, config.menuAppearance().accent().color);
        UiPaint.clippedGlow(g, x, y, w, h, radius, x + w * .18f, y, w * .55f,
                UiPaint.alpha(palette.accent, .18f * opacity), 1);
        UiPaint.clippedGlow(g, x, y, w, h, radius, x + w, y + h, w * .46f,
                UiPaint.alpha(0xff81cfff, .12f * opacity), 1);
        UiPaint.rounded(g, x + 12, y, w - 24, 1, .5f, UiPaint.alpha(0xffffffff, .44f * opacity));
    }
}
