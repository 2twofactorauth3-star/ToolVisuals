package ru.he3hauka.toolvisuals.client.gui.render;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import ru.he3hauka.toolvisuals.client.gui.text.UiTextStyle;
import ru.he3hauka.toolvisuals.client.optimization.Optimizations;
import ru.he3hauka.toolvisuals.client.optimization.cache.BoundedCache;

import static ru.he3hauka.toolvisuals.client.module.VisualSetting.OPT_UI_METRICS;

public final class UiTextRasterizer {
    private static final EnumMap<UiTextStyle,Font> FACES = load("unbounded-");
    private static final EnumMap<UiTextStyle,Font> FALLBACK = load("google-sans-");
    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
    private record Key(int pixels,UiTextStyle style) {}
    private static final ConcurrentHashMap<Key, Metrics> METRICS = new ConcurrentHashMap<>();
    private UiTextRasterizer() {}

    private static EnumMap<UiTextStyle,Font> load(String family) {
        var faces=new EnumMap<UiTextStyle,Font>(UiTextStyle.class);
        for(var style:UiTextStyle.values())faces.put(style,load(style,family));
        return faces;
    }

    private static Font load(UiTextStyle style,String family) {
        String resource="/assets/toolvisuals/font/"+family+style.face.toLowerCase(Locale.ROOT)+".ttf";
        try (var stream = UiTextRasterizer.class.getResourceAsStream(resource)) {
            if (stream == null) throw new IllegalStateException("Missing "+resource);
            return Font.createFont(Font.TRUETYPE_FONT, stream);
        } catch (Exception exception) { throw new IllegalStateException("Cannot load UI font", exception); }
    }

    public static float width(String text) { return metrics(15).width(text); }

    public static final class Metrics {
        public final int baseline, capHeight, height;
        public final float capExtent;
        private final Font font, fallback, system;
        private final BoundedCache<String,Float> widths = new BoundedCache<>(512);
        private Metrics(int pixels,UiTextStyle style) {
            font=FACES.get(style).deriveFont(Map.of(TextAttribute.SIZE,(float)pixels,TextAttribute.KERNING,TextAttribute.KERNING_ON));
            fallback=FALLBACK.get(style).deriveFont((float)pixels);
            system=new Font(Font.DIALOG,Font.PLAIN,pixels);
            var line = font.getLineMetrics("Hg", CONTEXT);
            baseline = (int)Math.ceil(line.getAscent());
            capExtent=(float)font.createGlyphVector(CONTEXT,"H").getVisualBounds().getHeight();
            capHeight = (int)Math.ceil(capExtent);
            height = baseline + (int)Math.ceil(line.getDescent() + line.getLeading());
        }
        private java.awt.font.TextLayout fallbackLayout(String text) {
            int first=font.canDisplayUpTo(text);
            if(first<0) return null;
            var runs=new java.text.AttributedString(text);
            runs.addAttribute(TextAttribute.FONT,font);
            for(int i=first;i<text.length();) {
                int cp=text.codePointAt(i), next=i+Character.charCount(cp);
                if(!font.canDisplay(cp)) runs.addAttribute(TextAttribute.FONT,
                        fallback.canDisplay(cp)?fallback:system,i,next);
                i=next;
            }
            return new java.awt.font.TextLayout(runs.getIterator(),CONTEXT);
        }
        public float width(String text) {
            boolean cached = Optimizations.enabled(OPT_UI_METRICS);
            if (cached) { Float width = widths.get(text); if (width != null) return width; }
            var layout=fallbackLayout(text);
            float width = layout==null ? (float)font.getStringBounds(text, CONTEXT).getWidth() : layout.getAdvance();
            if (cached) widths.put(text,width); return width;
        }
        public float centeredBaseline(float top, float height, float density) {
            return top + (height + capHeight / density) / 2;
        }
    }

    public static Metrics metrics(int pixels) { return metrics(pixels,UiTextStyle.REGULAR); }
    public static Metrics metrics(int pixels,UiTextStyle style) {
        return METRICS.computeIfAbsent(new Key(pixels,style),key->new Metrics(key.pixels,key.style));
    }

    public static BufferedImage rasterize(String text, int pixels) {
        return rasterize(text,pixels,UiTextStyle.REGULAR);
    }

    public static BufferedImage rasterize(String text,int pixels,UiTextStyle style) {
        Metrics metrics=metrics(pixels,style);
        Font font = metrics.font;
        int width = Math.max(1, (int)Math.ceil(metrics.width(text)) + 6);
        int height = metrics.height + 4;
        var image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        graphics.setFont(font); graphics.setColor(Color.WHITE);
        var layout=metrics.fallbackLayout(text);
        if(layout==null) graphics.drawString(text, 2, 2 + metrics.baseline);
        else layout.draw(graphics,2,2+metrics.baseline);
        graphics.dispose();
        return image;
    }

}
