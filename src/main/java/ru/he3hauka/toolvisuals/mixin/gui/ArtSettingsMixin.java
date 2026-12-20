package ru.he3hauka.toolvisuals.mixin.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.graffiti.GraffitiScreen;
import ru.he3hauka.toolvisuals.client.gui.module.VisualsScreen;
import ru.he3hauka.toolvisuals.client.module.VisualModule;
import ru.he3hauka.toolvisuals.client.talisman.GlintStrengthScreen;

@Mixin(value = VisualsScreen.class, remap = false)
abstract class ArtSettingsMixin {
    @Inject(method = "openSettings", at = @At("HEAD"), cancellable = true, remap = false)
    private void openArtPanel(VisualModule module, CallbackInfo callback) {
        if (module != VisualModule.GRAFFITI && module != VisualModule.TALISMAN_INDICATOR) return;
        if (!ToolVisualsClient.CONFIG.available(module)) return;
        Screen parent = (Screen)(Object)this;
        Minecraft.getInstance().gui.setScreen(module == VisualModule.GRAFFITI
                ? new GraffitiScreen(parent) : new GlintStrengthScreen(parent));
        callback.cancel();
    }
}
