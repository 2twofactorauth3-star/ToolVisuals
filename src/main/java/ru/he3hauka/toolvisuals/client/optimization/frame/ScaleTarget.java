package ru.he3hauka.toolvisuals.client.optimization.frame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.RenderPipelines;

final class ScaleTarget {
    static RenderTarget create(RenderTarget full, int width, int height) {
        return new TextureTarget("ToolVisuals World", width, height,
                full.getColorTexture().getFormat(), full.getDepthTexture().getFormat());
    }

    static void bind(RenderTarget target) {
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                target.getColorTexture(), new org.joml.Vector4f(0, 0, 0, 1), target.getDepthTexture(), 0);
    }

    static void restore(RenderTarget target) {
        bind(target);
    }

    static void present(RenderTarget source, RenderTarget full) {
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        try (var pass = encoder.createRenderPass(() -> "ToolVisuals Upscale", full.getColorTextureView(),
                java.util.Optional.empty(), full.getDepthTextureView(), java.util.OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.ENTITY_OUTLINE_BLIT));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("InSampler", source.getColorTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3, 1, 0, 0);
        }
    }
}
