package ru.he3hauka.toolvisuals.client.render.motionblur;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;
import ru.he3hauka.toolvisuals.mixin.motionblur.MotionBlurChainAccessor;
import ru.he3hauka.toolvisuals.mixin.motionblur.MotionBlurGameAccessor;
import ru.he3hauka.toolvisuals.mixin.motionblur.MotionBlurPassAccessor;

import ru.he3hauka.toolvisuals.client.hud.layout.HudMask;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;
import ru.he3hauka.toolvisuals.client.render.filter.RenderOption;

public final class HudBlur {
    private static final Identifier EFFECT=Identifier.parse("toolvisuals:hud_blur");
    private HudBlur() {}
    private static float[] mask() {
        var client=Minecraft.getInstance();
        if(client.level==null || client.player==null || client.getWindow().isIconified()
                || NoRender.hides(RenderOption.POST_EFFECTS) || NoRender.hides(RenderOption.ALL_HUD)) return null;
        return HudMask.snapshot();
    }

    private static volatile float[] pending;
    public static void request(List<Identifier> effects) {
        pending=mask();
        if(pending!=null && !effects.contains(EFFECT)) effects.add(EFFECT);
    }
    public static void prepare(GameRenderer renderer) {
        var data=pending;
        if(data==null) return;
        for(var chain:((MotionBlurGameAccessor)renderer).toolvisuals$motionEffects()) {
            if(!EFFECT.equals(chain.id())) continue;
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
                        encoder.submit();
                    }
                }
            }
        }
    }
}
