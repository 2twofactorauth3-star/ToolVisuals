package ru.he3hauka.toolvisuals.mixin.pvp;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.he3hauka.toolvisuals.client.pvp.ShieldRenderData;
import ru.he3hauka.toolvisuals.client.pvp.ShieldStatus;

@Mixin(SpecialModelWrapper.class)
public abstract class ShieldModelDataMixin {
    @WrapOperation(method = "update", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/special/SpecialModelRenderer;extractArgument(Lnet/minecraft/world/item/ItemStack;)Ljava/lang/Object;"))
    private Object toolvisuals$heldShield(SpecialModelRenderer<?> renderer, ItemStack stack, Operation<Object> original,
                                         @Local(argsOnly = true) ItemDisplayContext display, @Local(argsOnly = true) ItemOwner owner) {
        Object data = original.call(renderer, stack);
        if (!(renderer instanceof ShieldSpecialRenderer) || !(data instanceof DataComponentMap map)) return data;
        int tint = ShieldStatus.heldTint(owner, stack, display);
        return tint == 0 ? data : new ShieldRenderData(map, tint);
    }
}
