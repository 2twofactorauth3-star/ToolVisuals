package ru.he3hauka.toolvisuals.mixin.replay;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.he3hauka.toolvisuals.client.replay.video.ClipRecorder;

@Mixin(Minecraft.class)
abstract class ClipCaptureMixin {
    @Inject(method = "runTick", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V"))
    private void toolvisuals$video(CallbackInfo ci) {
        var client = (Minecraft) (Object) this;
        ru.he3hauka.toolvisuals.client.replay.video.GpuCapture.poll();
        ClipRecorder.frame(client, client.getMainRenderTarget());
    }
}
