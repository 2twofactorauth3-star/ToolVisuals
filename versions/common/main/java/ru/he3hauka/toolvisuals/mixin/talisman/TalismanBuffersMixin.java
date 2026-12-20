package ru.he3hauka.toolvisuals.mixin.talisman;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.he3hauka.toolvisuals.client.talisman.RuneRenderTypes;

@Mixin(RenderBuffers.class)
public abstract class TalismanBuffersMixin {

    @Inject(method = "put", at = @At("RETURN"))
    private static void toolvisuals$buffers(Object2ObjectLinkedOpenHashMap<RenderType, ByteBufferBuilder> buffers,
                                             RenderType type, CallbackInfo ci) {
        if (type != RenderTypes.glint()) return;
        for (var layer : RuneRenderTypes.GLINT) buffers.put(layer, new ByteBufferBuilder(4096));
    }
}
