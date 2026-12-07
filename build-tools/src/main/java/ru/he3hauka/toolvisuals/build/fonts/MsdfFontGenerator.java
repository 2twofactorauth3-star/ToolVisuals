package ru.he3hauka.toolvisuals.build.fonts;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.Map;

public final class MsdfFontGenerator {
    private static final int EM=64,PIXEL_RANGE=10,ATLAS_WIDTH=2048,ATLAS_HEIGHT=640;
    private static final String TOOL_SHA256="92ea31177dcc375b350436b64f704b17c87c67ba4578d1b235c0cf7df0ea1510";
    private static final FontRenderContext CONTEXT=new FontRenderContext(null,true,true);
    private MsdfFontGenerator() {}

    public static void main(String[] args) throws Exception {
        Path folder=Path.of(args[0]),tool=Path.of(args[1]);
        if(!digest(tool).equals(TOOL_SHA256))throw new IllegalStateException("Expected official MSDF Atlas Generator 1.4 Windows x64 binary");
        for(String face:new String[]{"regular","medium","semibold"})generate(folder,tool,face);
    }
    private static String digest(Path path) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
    }
    private static void generate(Path folder,Path tool,String face) throws Exception {
        Path source=folder.resolve("google-sans-"+face+".ttf");
        Font font;
        try(var input=Files.newInputStream(source)){font=Font.createFont(Font.TRUETYPE_FONT,input).deriveFont((float)EM);}
        var selected=new LinkedHashSet<Integer>();
        for(int[] range:new int[][]{{32,127},{160,256},{0x400,0x530}})for(int code=range[0];code<range[1];code++)if(font.canDisplay(code))selected.add(code);
        "–—‑…•−∞←↑→↓↔✓✕●○★☆".codePoints().filter(font::canDisplay).forEach(selected::add);
        Path charset=folder.resolve(".charset-"+face+".txt"),raw=folder.resolve(".atlas-"+face+".json");
        Files.writeString(charset,String.join(" ",selected.stream().map(code->"0x"+Integer.toHexString(code)).toList()));
        try {
            var command=new ProcessBuilder(tool.toAbsolutePath().toString(),"-font",source.toAbsolutePath().toString(),"-charset",charset.toAbsolutePath().toString(),"-type","mtsdf","-format","png","-imageout",folder.resolve("distance-"+face+".png").toAbsolutePath().toString(),"-json",raw.toAbsolutePath().toString(),"-size",""+EM,"-pxrange",""+PIXEL_RANGE,"-dimensions",""+ATLAS_WIDTH,""+ATLAS_HEIGHT,"-yorigin","top","-threads","2");
            if(command.inheritIO().start().waitFor()!=0)throw new IllegalStateException("MSDF generation failed for "+face);
            var atlas=JsonParser.parseString(Files.readString(raw)).getAsJsonObject();
            var header=atlas.getAsJsonObject("atlas");
            if(!header.get("type").getAsString().equals("mtsdf")||!header.get("yOrigin").getAsString().equals("top")||header.get("size").getAsInt()!=EM||header.get("distanceRange").getAsInt()!=PIXEL_RANGE)throw new IllegalStateException("Unexpected MTSDF atlas format");
            var metadata=new JsonObject();metadata.addProperty("em",EM);metadata.addProperty("range",PIXEL_RANGE);metadata.addProperty("kind","mtsdf");
            metadata.addProperty("width",header.get("width").getAsInt());metadata.addProperty("height",header.get("height").getAsInt());
            metadata.addProperty("sourceSha256",digest(source));metadata.addProperty("generatorSha256",TOOL_SHA256);
            var glyphs=new JsonArray();var codes=new ArrayList<Integer>();var advances=new ArrayList<Float>();
            for(var entry:atlas.getAsJsonArray("glyphs")) {
                var glyph=entry.getAsJsonObject();int code=glyph.get("unicode").getAsInt();float advance=glyph.get("advance").getAsFloat()*EM;
                var result=new JsonObject();result.addProperty("code",code);result.addProperty("advance",advance);
                var pixels=glyph.getAsJsonObject("atlasBounds");var plane=glyph.getAsJsonObject("planeBounds");
                result.addProperty("x",pixels==null?0:pixels.get("left").getAsFloat());result.addProperty("y",pixels==null?0:pixels.get("top").getAsFloat());
                result.addProperty("width",pixels==null?0:Math.round(pixels.get("right").getAsFloat()-pixels.get("left").getAsFloat()));
                result.addProperty("height",pixels==null?0:Math.round(pixels.get("bottom").getAsFloat()-pixels.get("top").getAsFloat()));
                result.addProperty("left",plane==null?0:plane.get("left").getAsFloat()*EM);result.addProperty("top",plane==null?0:plane.get("top").getAsFloat()*EM);
                glyphs.add(result);codes.add(code);advances.add(advance);
            }
            metadata.add("glyphs",glyphs);var kernings=new JsonArray();
            var layoutFont=font.deriveFont(Map.of(TextAttribute.KERNING,TextAttribute.KERNING_ON));
            char[] pair=new char[2];
            for(int first=0;first<codes.size();first++)for(int second=0;second<codes.size();second++) {
                int a=codes.get(first),b=codes.get(second);
                if(Character.getType(a)==Character.NON_SPACING_MARK||Character.getType(b)==Character.NON_SPACING_MARK)continue;
                pair[0]=(char)a;pair[1]=(char)b;
                var vector=layoutFont.layoutGlyphVector(CONTEXT,pair,0,2,Font.LAYOUT_LEFT_TO_RIGHT);
                if(vector.getNumGlyphs()!=2)continue;
                float adjustment=(float)vector.getGlyphPosition(2).getX()-advances.get(first)-advances.get(second);
                if(Math.abs(adjustment)/EM<.002f/48)continue;
                var value=new JsonObject();value.addProperty("first",a);value.addProperty("second",b);value.addProperty("advance",adjustment);kernings.add(value);
            }
            metadata.add("kerning",kernings);
            Files.writeString(folder.resolve("distance-"+face+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(metadata)+"\n");
            System.out.println("MTSDF_FONT_GENERATED "+face+" glyphs="+glyphs.size()+" kerning="+kernings.size());
        } finally { Files.deleteIfExists(charset);Files.deleteIfExists(raw); }
    }
}
