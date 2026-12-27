package ru.he3hauka.toolvisuals.mixin.replay;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.he3hauka.toolvisuals.client.replay.video.ClipRecorder;

@Mixin(Minecraft.class)
abstract class ClipCaptureMixin {
    @Inject(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/device/GpuSurface;blitFromTexture(Lcom/mojang/renderpearl/api/commands/CommandEncoder;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V"))
    private void toolvisuals$video(CallbackInfo ci) {
        var client = (Minecraft) (Object) this;
        ClipRecorder.frame(client, client.gameRenderer.mainRenderTarget());
    }
}
