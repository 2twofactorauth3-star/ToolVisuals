package ru.he3hauka.toolvisuals.mixin.optimization;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.he3hauka.toolvisuals.client.optimization.DetailLevel;

@Mixin(EntityRenderer.class)
abstract class EntityDetailMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void toolvisuals$detailLevel(Entity entity, EntityRenderState state, float partial, CallbackInfo ci) {
        ((DetailLevel.State)state).toolvisuals$detail(DetailLevel.flags(entity));
    }

    @Inject(method = "extractShadow", at = @At("HEAD"), cancellable = true)
    private void toolvisuals$shadow(EntityRenderState state, Minecraft client, Level level, CallbackInfo ci) {
        if (DetailLevel.shadow(state)) {
            state.shadowPieces.clear();
            ci.cancel();
        }
    }
}
