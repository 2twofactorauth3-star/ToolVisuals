package ru.he3hauka.toolvisuals.mixin.world;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.level.LevelReader;
import ru.he3hauka.toolvisuals.client.optimization.DetailLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.he3hauka.toolvisuals.client.render.filter.NoRender;

import static ru.he3hauka.toolvisuals.client.render.filter.RenderOption.ENTITY_SHADOWS;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityShadowMixin {
    @Inject(method="renderShadow",at=@At("HEAD"),cancellable=true)
    private static void toolvisuals$shadow(PoseStack pose, MultiBufferSource source, EntityRenderState state,
                                            float strength, float partial, LevelReader world, float radius, CallbackInfo callback) {
        if (NoRender.hides(ENTITY_SHADOWS) || DetailLevel.shadow(state)) callback.cancel();
    }
}
