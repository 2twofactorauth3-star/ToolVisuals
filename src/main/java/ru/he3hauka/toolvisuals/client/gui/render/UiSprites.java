package ru.he3hauka.toolvisuals.client.gui.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import ru.he3hauka.toolvisuals.client.gui.surface.RoundedGlow;
import ru.he3hauka.toolvisuals.client.gui.surface.UiSurface;
import ru.he3hauka.toolvisuals.client.gui.text.TextRasterSizing;

public final class UiSprites {
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();


    public static void aimCorners(GuiGraphicsExtractor graphics, boolean ready, float size, Supplier<BufferedImage> draw) {
        var id = texture(ready ? "aim_corners" : "aim_recharge", draw, true);
        blit(graphics, id, -size / 2, -size / 2, size, size, 0, 0, 256, 256, 256, 0xffffffff);
    }

    public static void colorWheel(GuiGraphicsExtractor g,float x,float y,float size) {
        int pixels=256;
        var id=texture("color_wheel",()->UiRasterizer.colorWheel(pixels),true);
        g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(size/pixels,size/pixels);
        g.blit(RenderPipelines.GUI_TEXTURED,id,0,0,0,0,pixels,pixels,pixels,pixels,0xffffffff);g.pose().popMatrix();
    }

    public static final class SmoothTexture extends DynamicTexture {
        public SmoothTexture(String label, NativeImage pixels) {
            super(() -> label, pixels);
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    public static float pixelsPerUnit(GuiGraphicsExtractor graphics) {
        var pose = graphics.pose();
        var window=Minecraft.getInstance().getWindow();
        return TextRasterSizing.density(pose.m00(),pose.m01(),pose.m10(),pose.m11(),
                TextRasterSizing.pixelRatio(window.getWidth(),graphics.guiWidth(),window.getGuiScale()),TextRasterSizing.pixelRatio(window.getHeight(),graphics.guiHeight(),window.getGuiScale()));
    }
    static void clear(){var manager=Minecraft.getInstance().getTextureManager();for(var id:TEXTURES.values())manager.release(id);TEXTURES.clear();}

    private static Identifier texture(String name, Supplier<BufferedImage> rasterize) {
        return texture(name,rasterize,false);
    }
    private static Identifier texture(String name, Supplier<BufferedImage> rasterize,boolean colored) {
        return TEXTURES.computeIfAbsent(name, key -> {
            BufferedImage image = rasterize.get();
            NativeImage pixels = new NativeImage(image.getWidth(), image.getHeight(), false);
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                int alpha = image.getRGB(x, y) >>> 24;
                 
                pixels.setPixel(x, y, colored ? image.getRGB(x,y) : alpha << 24 | 0xffffff);
            }
            Identifier id = Identifier.fromNamespaceAndPath("toolvisuals", "ui_cache/" + key);
            Minecraft.getInstance().getTextureManager().register(id, new SmoothTexture(id.toString(), pixels));
            return id;
        });
    }

    static void icon(GuiGraphicsExtractor graphics, UiPaint.Icon icon, float x, float y, float size, int color) {
        int pixels = UiRasterSizes.icon(Math.round(size * pixelsPerUnit(graphics)));
        Identifier texture = texture("icon_" + icon.name().toLowerCase(Locale.ROOT) + "_" + pixels,
                () -> UiRasterizer.icon(icon, pixels), icon == UiPaint.Icon.FLAG_RU || icon == UiPaint.Icon.FLAG_GB);
        blit(graphics, texture, x, y, size, size, 0, 0, pixels, pixels, pixels, color);
    }

    static void material(GuiGraphicsExtractor g,UiSurface surface,boolean light,float x,float y,float width,float height,float scale,float opacity) {
        if(width<=0||height<=0||scale<=0||opacity<.005f)return;
        var id=texture("surface_"+surface.name().toLowerCase(Locale.ROOT)+(light?"_light":"_dark"),()->surface.rasterize(light),true);
        float padding=surface.padding*scale;
        float rx=Math.min(surface.radius*scale,width*.5f), ry=Math.min(surface.radius*scale,height*.5f);
        float[] xs={x-padding,x+rx,x+width-rx,x+width+padding};
        float[] ys={y-padding,y+ry,y+height-ry,y+height+padding};
        int[] source={0,surface.corner,surface.pixels-surface.corner,surface.pixels};
        int color=UiPaint.alpha(0xffffffff,opacity);
        for(int row=0;row<3;row++)for(int col=0;col<3;col++)
            blit(g,id,xs[col],ys[row],xs[col+1]-xs[col],ys[row+1]-ys[row],source[col],source[row],
                    source[col+1]-source[col],source[row+1]-source[row],surface.pixels,color);
    }

    static void clippedGlow(GuiGraphicsExtractor g,float x,float y,float width,float height,float corner,float cx,float cy,float radius,int color,float opacity) {
        if(radius<=0||opacity<.005f)return;
        var id=texture("spotlight",RoundedGlow::rasterize);
        float ratio=RoundedGlow.PIXELS/(radius*2);
        RoundedGlow.visit(x,y,width,height,corner,cx,cy,radius,(left,top,w,h)->
                blit(g,id,left,top,w,h,(left-cx+radius)*ratio,(top-cy+radius)*ratio,
                        Math.max(1,Math.round(w*ratio)),Math.max(1,Math.round(h*ratio)),RoundedGlow.PIXELS,UiPaint.alpha(color,opacity)));
    }
    static void radialSegment(GuiGraphicsExtractor g,float x,float y,float inner,float outer,int index,int count,int color) {
        int pixels=UiRasterSizes.mask(Math.round(outer*2*pixelsPerUnit(g))),ratio=Math.round(inner/outer*1000);
        var id=texture("radial_"+pixels+"_"+ratio+"_"+count,()->UiRasterizer.radialSegment(pixels,ratio/1000f,0,count));
        g.pose().pushMatrix();g.pose().translate(x,y);g.pose().rotate((float)(index*Math.TAU/count));
        blit(g,id,-outer,-outer,outer*2,outer*2,0,0,pixels,pixels,pixels,color);g.pose().popMatrix();
    }

    static void rounded(GuiGraphicsExtractor g, float x, float y, float width, float height, float r, int color) {
        var id = texture("rounded", () -> {
            var white = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            white.setRGB(0, 0, 0xffffffff);
            return white;
        });
        int u = Math.round((width / r + 1) * 4096);
        int v = Math.round((height / r + 1) * 4096);
        g.pose().pushMatrix();
        try {
            g.pose().translate(x - r * .5f, y - r * .5f);
            g.pose().scale(width + r, height + r);
            g.blit(UiPipelines.ROUNDED, id, 0, 0, -.5f * u, -.5f * v, 1, 1, u, v, 4096, 4096, color);
        } finally { g.pose().popMatrix(); }
    }

    public static void ring(GuiGraphicsExtractor graphics, float x, float y, float radius, float width, int color) {
        float diameter = radius * 2 + width;
         
        int stroke = Math.clamp(Math.round(width / diameter * 128), 1, 126);
        Identifier id = texture("ring_" + stroke, () -> UiRasterizer.ring(128, stroke));
        blit(graphics, id, x - diameter / 2, y - diameter / 2, diameter, diameter, 0, 0, 128, 128, 128, color);
    }

    private static void blit(GuiGraphicsExtractor graphics, Identifier texture, float x, float y, float width, float height,
                             float u,float v,int sourceWidth,int sourceHeight,int pixels,int color) {
        if (width <= 0 || height <= 0) return;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(width, height);
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, u, v, 1, 1,
                sourceWidth, sourceHeight, pixels, pixels, color);
        graphics.pose().popMatrix();
    }
}
