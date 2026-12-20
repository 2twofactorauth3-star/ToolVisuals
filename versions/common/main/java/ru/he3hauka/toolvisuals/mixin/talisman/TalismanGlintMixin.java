package ru.he3hauka.toolvisuals.mixin.talisman;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.he3hauka.toolvisuals.client.talisman.*;

@Mixin(ItemRenderer.class)
public abstract class TalismanGlintMixin {
    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/entity/ItemRenderer;getFoilBuffer(Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/rendertype/RenderType;ZZ)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private static VertexConsumer toolvisuals$glint(MultiBufferSource buffers, RenderType type, boolean item,
            boolean foil, Operation<VertexConsumer> original, @Local(argsOnly = true) int[] tints) {
        var shade = foil ? RuneGlint.lookup(tints) : null;
        if (shade == null || !RuneTextures.prepare(shade)) return original.call(buffers, type, item, foil);

        int index = shade.slot * 3;
        var layers = RuneRenderTypes.GLINT;
        return VertexMultiConsumer.create(buffers.getBuffer(layers[index]), buffers.getBuffer(layers[index + 1]),
                buffers.getBuffer(layers[index + 2]), buffers.getBuffer(type));
    }
}
