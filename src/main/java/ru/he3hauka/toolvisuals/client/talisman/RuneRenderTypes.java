package ru.he3hauka.toolvisuals.client.talisman;

import java.util.HashMap;
import java.util.LinkedHashMap;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import ru.he3hauka.toolvisuals.mixin.render.RenderSetupAccessor;
import ru.he3hauka.toolvisuals.mixin.render.RenderTypeAccessor;

public final class RuneRenderTypes {
    private static final LinkedHashMap<RenderType, RenderType[]> TYPES = new LinkedHashMap<>(16, .75f, true);

    private RuneRenderTypes() {}

    public static RenderType glint(RenderType original, RunePalette.Shade shade) {
        if (!RuneTextures.prepare(shade)) return original;
        var variants = TYPES.computeIfAbsent(original, key -> new RenderType[RunePalette.LIMIT]);
        if (TYPES.size() > 64) TYPES.pollFirstEntry();
        if (variants[shade.slot] == null) {
            var setup = ((RenderTypeAccessor)(Object)original).toolvisuals$state();
            var access = (RenderSetupAccessor)(Object)setup;
            var textures = new HashMap<String, Object>(access.toolvisuals$textures());
            var replacement = RenderSetup.builder(original.pipeline())
                    .withTexture("GlintSampler", RuneTextures.id(shade.slot)).createRenderSetup();
            textures.putAll(((RenderSetupAccessor)(Object)replacement).toolvisuals$textures());
            var colored = RenderSetupAccessor.toolvisuals$create(original.pipeline(), access.toolvisuals$oit(), textures,
                    access.toolvisuals$lightmap(), access.toolvisuals$overlay(), access.toolvisuals$layering(),
                    access.toolvisuals$transform(), access.toolvisuals$outline(), access.toolvisuals$outlineName(),
                    access.toolvisuals$crumbling(), access.toolvisuals$sort(), access.toolvisuals$solid());
            variants[shade.slot] = RenderTypeAccessor.toolvisuals$create("toolvisuals_rune_glint", colored);
        }
        return variants[shade.slot];
    }
}
