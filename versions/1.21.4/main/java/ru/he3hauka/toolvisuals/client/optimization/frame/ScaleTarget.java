package ru.he3hauka.toolvisuals.client.optimization.frame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import org.lwjgl.opengl.GL30;

final class ScaleTarget {
    static RenderTarget create(RenderTarget full, int width, int height) {
        return new TextureTarget(width, height, true);
    }

    static void bind(RenderTarget target) {
        target.clear();
        target.bindWrite(true);
    }

    static void restore(RenderTarget target) {
        target.bindWrite(true);
    }

    static void present(RenderTarget source, RenderTarget full) {
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, full.frameBufferId);
            GL30.glBlitFramebuffer(0, 0, source.width, source.height, 0, 0, full.width, full.height,
                    GL30.GL_COLOR_BUFFER_BIT, GL30.GL_LINEAR);
        } finally {
            restore(full);
        }
    }
}
