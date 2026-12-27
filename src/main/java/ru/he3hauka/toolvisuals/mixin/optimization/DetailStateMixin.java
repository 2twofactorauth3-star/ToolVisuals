package ru.he3hauka.toolvisuals.mixin.optimization;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.he3hauka.toolvisuals.client.optimization.DetailLevel;

@Mixin(EntityRenderState.class)
public abstract class DetailStateMixin implements DetailLevel.State {
    @Unique private int toolvisuals$detail;

    public int toolvisuals$detail() {
        return toolvisuals$detail;
    }

    public void toolvisuals$detail(int flags) {
        toolvisuals$detail = flags;
    }
}
