package ru.he3hauka.toolvisuals.mixin.pvp;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.core.component.DataComponentMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import ru.he3hauka.toolvisuals.client.pvp.ShieldRenderData;

@Mixin(ShieldSpecialRenderer.class)
public abstract class ShieldModelTintMixin {
    private static final String SUBMIT = "submit(Lnet/minecraft/core/component/DataComponentMap;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V";
    private static final String TINTED_MODEL = ";submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V";

    @ModifyArg(method = SUBMIT, index = 6, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector" + TINTED_MODEL))
    private int toolvisuals$foilShield(int color, @Local(argsOnly = true) DataComponentMap data) {
        return ShieldRenderData.color(data, color);
    }

    @ModifyArg(method = SUBMIT, index = 6, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector" + TINTED_MODEL))
    private int toolvisuals$orderedShield(int color, @Local(argsOnly = true) DataComponentMap data) {
        return ShieldRenderData.color(data, color);
    }

    @ModifyArg(method = SUBMIT, index = 5, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;IIILnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;I)V"))
    private int toolvisuals$shieldColor(int color, @Local(argsOnly = true) DataComponentMap data) {
        return ShieldRenderData.color(data, color);
    }
}
