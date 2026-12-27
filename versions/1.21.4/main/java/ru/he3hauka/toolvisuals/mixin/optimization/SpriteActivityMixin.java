package ru.he3hauka.toolvisuals.mixin.optimization;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.he3hauka.toolvisuals.client.optimization.frame.FluidActivity;

@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$Ticker")
abstract class SpriteActivityMixin implements FluidActivity.Sprite {
    @Unique private int toolvisuals$kind;
    @Unique private int toolvisuals$counter;

    public void toolvisuals$fluid(int kind) {
        toolvisuals$kind = kind;
    }

    @Inject(method = "tickAndUpload", at = @At("HEAD"), cancellable = true)
    private void toolvisuals$pace(CallbackInfo ci) {
        if (toolvisuals$kind != 0 && FluidActivity.slow(toolvisuals$kind) && (++toolvisuals$counter & 3) != 0)
            ci.cancel();
    }
}
