package ru.he3hauka.toolvisuals.client.compatibility.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.util.LinkedHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.ShaderProgram;
import net.minecraft.resources.ResourceLocation;

public final class RasterPipelines {
    private static final ShaderProgram TEXT=new ShaderProgram(ResourceLocation.parse("toolvisuals:core/ui_text"),DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,ShaderDefines.EMPTY);
    private static final ShaderProgram RASTER=new ShaderProgram(ResourceLocation.parse("toolvisuals:core/ui_raster_text"),DefaultVertexFormat.POSITION_TEX_COLOR,ShaderDefines.EMPTY);
    private static final ShaderProgram DISTANCE=new ShaderProgram(ResourceLocation.parse("toolvisuals:core/ui_distance_text"),DefaultVertexFormat.POSITION_TEX_COLOR,ShaderDefines.EMPTY);
    private static final ShaderProgram ROUNDED=new ShaderProgram(ResourceLocation.parse("toolvisuals:core/ui_rounded"),DefaultVertexFormat.POSITION_TEX_COLOR,ShaderDefines.EMPTY);
    private static final LinkedHashMap<RenderType,RenderType> TEXTURES=new LinkedHashMap<>(128,.75f,true),GLYPHS=new LinkedHashMap<>(32,.75f,true);
    private static final LinkedHashMap<RenderType,RenderType> SHAPES=new LinkedHashMap<>();
    private RasterPipelines() {}
    public static RenderType text(ResourceLocation texture){return glyph(RenderType.textIntensity(texture));}
    public static RenderType glyph(RenderType original){return type(GLYPHS,original,TEXT);}
    public static RenderType raster(ResourceLocation texture){return type(TEXTURES,RenderType.guiTextured(texture),RASTER);}
    public static RenderType distance(ResourceLocation texture){return type(TEXTURES,RenderType.guiTextured(texture),DISTANCE);}
    public static RenderType rounded(ResourceLocation texture){return type(SHAPES,RenderType.guiTextured(texture),ROUNDED);}
    private static RenderType type(LinkedHashMap<RenderType,RenderType> cache,RenderType original,ShaderProgram shader){var type=cache.computeIfAbsent(original,key->new LegacyRenderType("toolvisuals_raster_text",key,()->RenderSystem.setShader(shader)));if(cache.size()>512)cache.remove(cache.keySet().iterator().next());return type;}
}
