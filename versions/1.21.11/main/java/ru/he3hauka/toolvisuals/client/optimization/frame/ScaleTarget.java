package ru.he3hauka.toolvisuals.client.optimization.frame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.renderer.RenderPipelines;

final class ScaleTarget {
    static RenderTarget create(RenderTarget full, int width, int height) {
        return new TextureTarget("ToolVisuals World", width, height, true);
    }

    static void bind(RenderTarget target) {
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                target.getColorTexture(), 0xff000000, target.getDepthTexture(), 1);
    }

    static void restore(RenderTarget target) {
        bind(target);
    }

    static void present(RenderTarget source, RenderTarget full) {
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        try (var pass = encoder.createRenderPass(() -> "ToolVisuals Upscale", full.getColorTextureView(),
                java.util.OptionalInt.empty())) {
            pass.setPipeline(RenderPipelines.ENTITY_OUTLINE_BLIT);
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("InSampler", source.getColorTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
    }
}
