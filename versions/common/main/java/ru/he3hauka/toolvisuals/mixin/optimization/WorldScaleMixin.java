package ru.he3hauka.toolvisuals.mixin.optimization;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import ru.he3hauka.toolvisuals.client.optimization.frame.WorldResolution;

@Mixin(GameRenderer.class)
abstract class WorldScaleMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"))
    private void toolvisuals$world(GameRenderer renderer, DeltaTracker delta, Operation<Void> original) {
        RenderTarget full = Minecraft.getInstance().getMainRenderTarget();
        if (!WorldResolution.begin(full)) {
            original.call(renderer, delta);
            return;
        }
        try {
            original.call(renderer, delta);
        } finally {
            WorldResolution.finish(full);
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void toolvisuals$release(CallbackInfo ci) {
        WorldResolution.release();
    }
}
