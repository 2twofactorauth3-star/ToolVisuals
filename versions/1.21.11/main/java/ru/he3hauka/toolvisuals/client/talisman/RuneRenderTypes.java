package ru.he3hauka.toolvisuals.client.talisman;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.*;
import ru.he3hauka.toolvisuals.mixin.render.RenderTypeAccessor;

public final class RuneRenderTypes {
    public static final RenderType[] GLINT = new RenderType[RunePalette.LIMIT * 3];

    static {
        for (int i = 0; i < GLINT.length; i++) {
            var setup = RenderSetup.builder(RenderPipelines.GLINT)
                    .withTexture("Sampler0", RuneTextures.id(i / 3))
                    .setTextureTransform(TextureTransform.GLINT_TEXTURING)
                    .createRenderSetup();
            GLINT[i] = RenderTypeAccessor.toolvisuals$create("toolvisuals_rune_glint_" + i, setup);
        }
    }

    private RuneRenderTypes() {}
}
