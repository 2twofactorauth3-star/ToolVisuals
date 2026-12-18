package ru.he3hauka.toolvisuals.client.gui.text;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Arrays;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

public final class DistanceFont {
    private static final ConcurrentHashMap<UiTextStyle,DistanceFont> FACES=new ConcurrentHashMap<>();
    public static final int EM=64,PIXEL_RANGE=10;
    public final int width,height;
    public final String face;
    private final Glyph[] glyphs=new Glyph[0x2800];
    private final long[] kerningPairs;
    private final float[] kerningAdvances;
    public static final class Glyph {
        public final int width,height;
        public final float x,y,left,top,advance;
        private Glyph(float x,float y,int width,int height,float left,float top,float advance){this.x=x;this.y=y;this.width=width;this.height=height;this.left=left;this.top=top;this.advance=advance;}
    }
    private DistanceFont(UiTextStyle style){
        face=style.face.toLowerCase(Locale.ROOT);
        String resource="/assets/toolvisuals/font/distance-"+face+".json";
        try(var stream=DistanceFont.class.getResourceAsStream(resource)){
            if(stream==null)throw new IllegalStateException("Missing "+resource);
            var document=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
            if(document.get("em").getAsInt()!=EM||document.get("range").getAsInt()!=PIXEL_RANGE||!document.get("kind").getAsString().equals("mtsdf"))throw new IllegalStateException("Unsupported distance font format");
            width=document.get("width").getAsInt();height=document.get("height").getAsInt();
            if(width<=0||height<=0||width>2048||height>2048)throw new IllegalStateException("Distance font exceeds its texture budget");
            for(var entry:document.getAsJsonArray("glyphs")){
                var g=entry.getAsJsonObject();int code=g.get("code").getAsInt();
                var glyph=new Glyph(g.get("x").getAsFloat(),g.get("y").getAsFloat(),g.get("width").getAsInt(),g.get("height").getAsInt(),g.get("left").getAsFloat(),g.get("top").getAsFloat(),g.get("advance").getAsFloat());
                if(code<0||code>=glyphs.length||glyphs[code]!=null||glyph.x<0||glyph.y<0||glyph.width<0||glyph.height<0||glyph.x+glyph.width>width||glyph.y+glyph.height>height||!Float.isFinite(glyph.x)||!Float.isFinite(glyph.y)||!Float.isFinite(glyph.left)||!Float.isFinite(glyph.top)||!Float.isFinite(glyph.advance))throw new IllegalStateException("Invalid distance glyph");
                glyphs[code]=glyph;
            }
            var kerning=document.getAsJsonArray("kerning");
            if(kerning.size()>50000)throw new IllegalStateException("Kerning table exceeds its budget");
            var pairs=new TreeMap<Long,Float>();
            for(var entry:kerning){
                var pair=entry.getAsJsonObject();int first=pair.get("first").getAsInt(),second=pair.get("second").getAsInt();float advance=pair.get("advance").getAsFloat();
                if(glyph(first)==null||glyph(second)==null||!Float.isFinite(advance)||Math.abs(advance)>EM||pairs.put(pairKey(first,second),advance)!=null)throw new IllegalStateException("Invalid kerning pair");
            }
            kerningPairs=new long[pairs.size()];kerningAdvances=new float[pairs.size()];int at=0;
            for(var pair:pairs.entrySet()){kerningPairs[at]=pair.getKey();kerningAdvances[at++]=pair.getValue();}
        }catch(Exception error){throw new IllegalStateException("Cannot load distance font "+face,error);}
    }
    public static DistanceFont get(UiTextStyle style){return FACES.computeIfAbsent(style,DistanceFont::new);}
    public Glyph glyph(int code){return code>=0&&code<glyphs.length?glyphs[code]:null;}
    private static long pairKey(int first,int second){return (long)first<<32|second&0xffffffffL;}
    public float kerning(int first,int second){if(first<0)return 0;int index=Arrays.binarySearch(kerningPairs,pairKey(first,second));return index<0?0:kerningAdvances[index];}
    /** AWT starts a new shaping run on a script change, even after neutral spaces. */
    public static int script(int code,int previous) {
        if(code>=0x400 && code<0x530) return 2;
        if(code>='A' && code<='Z' || code>='a' && code<='z' || code>=0xc0 && code<=0xff && Character.isLetter(code)) return 1;
        return previous;
    }
    public float width(String text){
        float width=0;
        int previous=-1,run=0;
        for(int i=0;i<text.length();) {
            int code=text.codePointAt(i); i+=Character.charCount(code);
            int type=Character.getType(code);
            var glyph=glyph(code);
            if(glyph==null || type==Character.NON_SPACING_MARK || type==Character.COMBINING_SPACING_MARK
                    || type==Character.ENCLOSING_MARK || type==Character.FORMAT) return Float.NaN;
            int next=script(code,run);
            if(run==0 || run==next) width+=kerning(previous,code);
            width+=glyph.advance;
            previous=code; run=next;
        }
        return width;
    }
}
