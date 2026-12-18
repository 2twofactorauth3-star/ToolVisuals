package ru.he3hauka.toolvisuals.client.render.motionblur;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;
import ru.he3hauka.toolvisuals.client.diagnostics.error.ClientErrors;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;
import ru.he3hauka.toolvisuals.mixin.motionblur.MotionBlurChainAccessor;
import ru.he3hauka.toolvisuals.mixin.motionblur.MotionBlurGameAccessor;
import ru.he3hauka.toolvisuals.mixin.motionblur.MotionBlurPassAccessor;

import ru.he3hauka.toolvisuals.client.hud.layout.HudMask;

public final class HudBlur {
    private static final Identifier EFFECT=Identifier.parse("toolvisuals:hud_blur");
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
        try {
            var chain=client.getShaderManager().getPostChain(EFFECT,Set.of(PostChain.MAIN_TARGET_ID));
            if(chain==null) return;
            for(var pass:((MotionBlurChainAccessor)chain).toolvisuals$motionPasses()) {
                var uniforms=((MotionBlurPassAccessor)pass).toolvisuals$motionUniforms();
                var buffer=uniforms.get("HudMask");
                if(buffer==null) continue;
                try(var stack=MemoryStack.stackPush()) {
                    var bytes=stack.malloc(data.length*4);
                    bytes.asFloatBuffer().put(data);
                    if((buffer.usage() & GpuBuffer.USAGE_COPY_DST)==0) {
                        var replacement=RenderSystem.getDevice().createBuffer(()->"ToolVisuals HUD blur",
                                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,bytes);
                        uniforms.put("HudMask",replacement);
                        buffer.close();
                    } else {
                        var encoder=RenderSystem.getDevice().createCommandEncoder();
                        encoder.writeToBuffer(buffer.slice(),bytes);
                    }
                }
            }
            chain.process(client.getMainRenderTarget(),((MotionBlurGameAccessor)renderer).toolvisuals$motionPool());
        } catch(RuntimeException error) {
            retry=System.nanoTime()+5_000_000_000L;
            ClientErrors.report("Render HUD blur",error);
        }
    }
}
