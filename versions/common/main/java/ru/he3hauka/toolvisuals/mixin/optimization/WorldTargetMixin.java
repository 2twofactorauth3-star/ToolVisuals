package ru.he3hauka.toolvisuals.mixin.optimization;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.he3hauka.toolvisuals.client.optimization.frame.WorldResolution;

@Mixin(Minecraft.class)
abstract class WorldTargetMixin {
    @Inject(method = "getMainRenderTarget", at = @At("HEAD"), cancellable = true)
    private void toolvisuals$target(CallbackInfoReturnable<RenderTarget> ci) {
        if (WorldResolution.active != null) ci.setReturnValue(WorldResolution.active);
    }
}
