package ru.he3hauka.toolvisuals.mixin.talisman;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.he3hauka.toolvisuals.client.talisman.RuneGlint;
import ru.he3hauka.toolvisuals.client.talisman.RunePalette;

@Mixin(ItemStackRenderState.LayerRenderState.class)
public abstract class TalismanLayerMixin implements RuneGlint.Layer {
    @Unique private RunePalette.Shade toolvisuals$rune;

    @Override public void toolvisuals$setRune(RunePalette.Shade shade) {
        toolvisuals$rune = shade;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void toolvisuals$clearRune(CallbackInfo ci) {
        toolvisuals$rune = null;
    }

    @ModifyArg(method = "submit", index = 5, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitItem(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;III[ILjava/util/List;Lnet/minecraft/client/renderer/rendertype/RenderType;Lnet/minecraft/client/renderer/item/ItemStackRenderState$FoilType;)V"))
    private int[] toolvisuals$submitRune(int[] tints) {
        return RuneGlint.mark(tints, toolvisuals$rune);
    }
}
