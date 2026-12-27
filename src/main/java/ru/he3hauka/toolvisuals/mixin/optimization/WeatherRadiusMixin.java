package ru.he3hauka.toolvisuals.mixin.optimization;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.he3hauka.toolvisuals.client.optimization.frame.FramePolicy;

@Mixin(WeatherEffectRenderer.class)
abstract class WeatherRadiusMixin {
    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;intValue()I", ordinal = 0))
    private int toolvisuals$radius(int original) {
        return FramePolicy.weather(original);
    }
}
