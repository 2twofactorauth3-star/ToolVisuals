package ru.he3hauka.toolvisuals.client.talisman;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class RuneData {
    private RuneData() {}

    static CompoundTag values(ItemStack stack) {
        if (!stack.is(Items.TOTEM_OF_UNDYING)) return null;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().get("PublicBukkitValues") instanceof CompoundTag tag ? tag : null;
    }

    static String id(CompoundTag values) {
        return values == null ? "" : values.getString("hrune:rune_id");
    }

    public static RunePalette.Shade shade(ItemStack stack, RunePalette palette) {
        return palette.entries.get(id(values(stack)));
    }
}
