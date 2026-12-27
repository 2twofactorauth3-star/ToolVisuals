package ru.he3hauka.toolvisuals.mixin.optimization;

import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.he3hauka.toolvisuals.client.optimization.frame.FluidActivity;

@Mixin(SpriteContents.class)
abstract class AtlasActivityMixin {
    @Inject(method = "createAnimationState", at = @At("RETURN"))
    private void toolvisuals$tag(CallbackInfoReturnable<?> ci) {
        var name = ((SpriteContents) (Object) this).name();
        if (ci.getReturnValue() instanceof FluidActivity.Sprite sprite && name.getNamespace().equals("minecraft"))
            sprite.toolvisuals$fluid(FluidActivity.kind(name.getPath()));
    }
}
