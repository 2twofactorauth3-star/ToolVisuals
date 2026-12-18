package ru.he3hauka.toolvisuals.client.render.motionblur;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import ru.he3hauka.toolvisuals.client.compatibility.render.LegacyRenderState;
import ru.he3hauka.toolvisuals.client.diagnostics.error.ClientErrors;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;
import ru.he3hauka.toolvisuals.mixin.motionblur.*;

import ru.he3hauka.toolvisuals.client.hud.layout.HudMask;

public final class HudBlur {
    private static final ResourceLocation EFFECT=ResourceLocation.parse("toolvisuals:hud_blur");
    private HudBlur() {}
    private static float[] mask() {
        var client=Minecraft.getInstance();
        if(client.level==null || client.player==null || client.getWindow().isIconified()
                || NoRender.hides(RenderOption.POST_EFFECTS) || NoRender.hides(RenderOption.ALL_HUD)) return null;
        return HudMask.snapshot();
    }

    private static long retry;
    public static void render(GameRenderer renderer) {
        if(System.nanoTime()<retry) return;
        var data=mask();
        if(data==null) return;
        var client=Minecraft.getInstance();
        try(var state=new LegacyRenderState()) {
            var chain=client.getShaderManager().getPostChain(EFFECT,Set.of(PostChain.MAIN_TARGET_ID));
            if(chain==null) return;
            for(var pass:((MotionBlurChainAccessor)chain).toolvisuals$motionPasses()) {
                var shader=pass.getShader();
                for(int i=0;i<1+2*(int)data[0];i++) {
                    var uniform=shader.getUniform("Mask"+i);
                    if(uniform!=null) uniform.set(data[4*i],data[4*i+1],data[4*i+2],data[4*i+3]);
                }
            }
            chain.process(client.getMainRenderTarget(),((MotionBlurGameAccessor)renderer).toolvisuals$motionPool());
        } catch(RuntimeException error) {
            retry=System.nanoTime()+5_000_000_000L;
            ClientErrors.report("Render HUD blur",error);
        }
    }
}
