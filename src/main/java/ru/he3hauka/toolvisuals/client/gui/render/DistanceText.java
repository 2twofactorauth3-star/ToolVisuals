package ru.he3hauka.toolvisuals.client.gui.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.EnumMap;
import java.util.function.DoubleToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import ru.he3hauka.toolvisuals.client.gui.text.DistanceFont;
import ru.he3hauka.toolvisuals.client.gui.text.UiTextStyle;

final class DistanceText {
    private static final EnumMap<UiTextStyle,Identifier> TEXTURES=new EnumMap<>(UiTextStyle.class);
    private DistanceText() {}
    private static Identifier texture(UiTextStyle style,DistanceFont font){
        return TEXTURES.computeIfAbsent(style,key->{
            String file="/assets/toolvisuals/font/distance-"+font.face+".png";
            try(var stream=DistanceText.class.getResourceAsStream(file)){
                if(stream==null)throw new IllegalStateException("Missing "+file);
                var image=NativeImage.read(stream);
                if(image.getWidth()!=font.width||image.getHeight()!=font.height){image.close();throw new IllegalStateException("Distance atlas dimensions differ");}
                var id=Identifier.fromNamespaceAndPath("toolvisuals","distance_text/"+font.face);
                Minecraft.getInstance().getTextureManager().register(id,new UiSprites.SmoothTexture(id.toString(),image));return id;
            }catch(Exception error){throw new IllegalStateException("Cannot upload distance font",error);}
        });
    }
    static boolean draw(GuiGraphicsExtractor graphics,String text,float x,float baseline,float scale,int color,UiTextStyle style,DoubleToIntFunction colors){
        var font=DistanceFont.get(style);float width=font.width(text);if(!Float.isFinite(width))return false;
        var texture=texture(style,font);float unit=15f*scale/DistanceFont.EM,cursor=0;int previous=-1,run=0;
        graphics.pose().pushMatrix();
        try{
            graphics.pose().translate(x,baseline);graphics.pose().scale(unit,unit);
            for(int i=0;i<text.length();){
                int code=text.codePointAt(i);i+=Character.charCount(code);var glyph=font.glyph(code);
                int next=DistanceFont.script(code,run);
                if(run==0 || run==next) cursor+=font.kerning(previous,code);
                run=next;
                if(glyph.width>0&&glyph.height>0){
                    int tint=colors==null?color:UiPaint.alpha(colors.applyAsInt((cursor+glyph.advance*.5f)/Math.max(1,width)),(color>>>24)/255f);
                    graphics.pose().pushMatrix();
                    try{graphics.pose().translate(cursor+glyph.left,glyph.top);graphics.blit(UiPipelines.DISTANCE_TEXT,texture,0,0,glyph.x,glyph.y,glyph.width,glyph.height,font.width,font.height,tint);}
                    finally{graphics.pose().popMatrix();}
                }
                cursor+=glyph.advance;previous=code;
            }
        }finally{graphics.pose().popMatrix();}
        return true;
    }
}
