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

    @ModifyArg(method = "render", index = 5, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderItem(Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II[ILnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/item/ItemStackRenderState$FoilType;)V"))
    private int[] toolvisuals$submitRune(int[] tints) {
        return RuneGlint.mark(tints, toolvisuals$rune);
    }
}
