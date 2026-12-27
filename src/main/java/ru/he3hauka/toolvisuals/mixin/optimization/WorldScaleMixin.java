package ru.he3hauka.toolvisuals.mixin.optimization;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.he3hauka.toolvisuals.client.optimization.frame.WorldResolution;

@Mixin(GameRenderer.class)
abstract class WorldScaleMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel()V"))
    private void toolvisuals$world(GameRenderer renderer, Operation<Void> original) {
        RenderTarget full = renderer.mainRenderTarget();
        if (!WorldResolution.begin(full)) {
            original.call(renderer);
            return;
        }
        try {
            original.call(renderer);
        } finally {
            WorldResolution.finish(full);
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void toolvisuals$release(CallbackInfo ci) {
        WorldResolution.release();
    }

    @Inject(method = "mainRenderTarget", at = @At("HEAD"), cancellable = true)
    private void toolvisuals$target(CallbackInfoReturnable<RenderTarget> ci) {
        if (WorldResolution.active != null) ci.setReturnValue(WorldResolution.active);
    }
}
