package ru.he3hauka.toolvisuals.mixin.optimization;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.he3hauka.toolvisuals.client.optimization.frame.FramePolicy;

@Mixin(FramerateLimitTracker.class)
abstract class IdleLimitMixin {
    @Inject(method = "onInputReceived", at = @At("HEAD"))
    private void toolvisuals$wake(CallbackInfo ci) {
        FramePolicy.activity();
    }

    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
    private void toolvisuals$idle(CallbackInfoReturnable<Integer> ci) {
        int original = ci.getReturnValueI();
        int cap = FramePolicy.limit(original);
        if (cap < original) ci.setReturnValue(cap);
    }
}
