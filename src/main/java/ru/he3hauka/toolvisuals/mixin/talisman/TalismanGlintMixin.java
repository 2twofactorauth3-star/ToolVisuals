package ru.he3hauka.toolvisuals.mixin.talisman;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.he3hauka.toolvisuals.client.talisman.RuneGlint;
import ru.he3hauka.toolvisuals.client.talisman.RuneRenderTypes;

@Mixin(ItemFeatureRenderer.class)
public abstract class TalismanGlintMixin {
    @ModifyExpressionValue(method = "prepareMainSubmit", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/resources/model/geometry/BakedQuad$MaterialInfo;itemGlintRenderType()Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType toolvisuals$glint(RenderType original, @Local(argsOnly = true) ItemFeatureRenderer.Submit submit) {
        var shade = RuneGlint.lookup(submit.tintLayers());
        return shade == null ? original : RuneRenderTypes.glint(original, shade);
    }
}
