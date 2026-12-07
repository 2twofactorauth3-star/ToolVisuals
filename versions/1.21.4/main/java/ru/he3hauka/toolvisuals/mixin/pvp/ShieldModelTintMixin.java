package ru.he3hauka.toolvisuals.mixin.pvp;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.core.component.DataComponentMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.he3hauka.toolvisuals.client.pvp.ShieldRenderData;

@Mixin(ShieldSpecialRenderer.class)
public abstract class ShieldModelTintMixin {
    @WrapOperation(method = "render(Lnet/minecraft/core/component/DataComponentMap;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IIZ)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
    private void toolvisuals$shieldColor(ModelPart part, PoseStack pose, VertexConsumer vertices, int light, int overlay,
                                         Operation<Void> original, @Local(argsOnly = true) DataComponentMap data) {
        if (data instanceof ShieldRenderData shield) part.render(pose, vertices, light, overlay, shield.tint());
        else original.call(part, pose, vertices, light, overlay);
    }
}
