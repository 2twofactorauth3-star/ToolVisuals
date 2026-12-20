package ru.he3hauka.toolvisuals.client.talisman;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.RenderType;
import ru.he3hauka.toolvisuals.client.compatibility.render.LegacyRenderType;

public final class RuneRenderTypes {
    public static final RenderType[] GLINT = new RenderType[RunePalette.LIMIT * 3];

    static {
        for (int i = 0; i < GLINT.length; i++) {
            var texture = RuneTextures.id(i / 3);
            GLINT[i] = new LegacyRenderType("toolvisuals_rune_glint_" + i, RenderType.glint(),
                    () -> RenderSystem.setShaderTexture(0, texture));
        }
    }

    private RuneRenderTypes() {}
}
