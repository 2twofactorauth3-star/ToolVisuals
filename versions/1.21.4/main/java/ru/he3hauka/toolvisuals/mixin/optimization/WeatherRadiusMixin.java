package ru.he3hauka.toolvisuals.mixin.optimization;

import org.spongepowered.asm.mixin.injection.ModifyVariable;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.he3hauka.toolvisuals.client.optimization.frame.FramePolicy;

@Mixin(WeatherEffectRenderer.class)
abstract class WeatherRadiusMixin {
    @ModifyVariable(method = "render(Lnet/minecraft/world/level/Level;Lnet/minecraft/client/renderer/MultiBufferSource;IFLnet/minecraft/world/phys/Vec3;)V", at = @At("STORE"), index = 7)
    private int toolvisuals$radius(int original) {
        return FramePolicy.weather(original);
    }
}
