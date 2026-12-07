package ru.he3hauka.toolvisuals.mixin.optimization;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.he3hauka.toolvisuals.client.optimization.occlusion.OcclusionService;

@Mixin(EntityRenderer.class)
public abstract class OccludedObjectsMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private void toolvisuals$occludeObjects(Entity entity, Frustum frustum, double x, double y, double z,
                                            CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && !(entity instanceof LivingEntity) && !entity.hasCustomName()
                && OcclusionService.hidden(entity)) result.setReturnValue(false);
    }
}
