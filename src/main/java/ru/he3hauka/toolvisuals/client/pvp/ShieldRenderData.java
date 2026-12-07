package ru.he3hauka.toolvisuals.client.pvp;

import java.util.Set;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;

/** Local render metadata. The shield's real item components stay intact. */
public record ShieldRenderData(DataComponentMap components, int tint) implements DataComponentMap {
    @Override public <T> T get(DataComponentType<? extends T> type) { return components.get(type); }
    @Override public Set<DataComponentType<?>> keySet() { return components.keySet(); }

    public static int color(DataComponentMap argument, int original) {
        return argument instanceof ShieldRenderData shield ? shield.tint : original;
    }
}
