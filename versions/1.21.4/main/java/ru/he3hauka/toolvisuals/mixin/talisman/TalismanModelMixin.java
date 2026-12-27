package ru.he3hauka.toolvisuals.mixin.talisman;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.potion.liquid.PotionLiquid;
import ru.he3hauka.toolvisuals.client.talisman.*;

@Mixin(ItemModelResolver.class)
public abstract class TalismanModelMixin {
    @Inject(method = "updateForTopItem", at = @At("RETURN"))
    private void toolvisuals$rune(ItemStackRenderState state, ItemStack stack, ItemDisplayContext display,
                                  boolean left, Level level, ItemOwner owner, int seed, CallbackInfo ci) {
        ru.he3hauka.toolvisuals.client.optimization.DetailLevel.glint(state, stack, display, owner);
        if (!stack.is(Items.TOTEM_OF_UNDYING) || !(state instanceof PotionLiquid.Layers layers)
                || !ToolVisualsClient.CONFIG.active(VisualModule.TALISMAN_INDICATOR)) return;
        if (display.firstPerson())
            display = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        else if (display == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || display == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
            display = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (!RuneGlint.visible(display, owner instanceof Player player ? player.getMainArm() : null)) return;
        var palette = TalismanIndicator.palette();
        if (palette == null) return;
        var shade = RuneData.shade(stack, palette);
        if (shade == null) return;
        for (int i = 0; i < layers.toolvisuals$potionLayerCount(); i++) {
            var layer = layers.toolvisuals$potionLayers()[i];
            layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
            ((RuneGlint.Layer) layer).toolvisuals$setRune(shade);
        }
    }
}
