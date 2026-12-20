package ru.he3hauka.toolvisuals.client.talisman;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;

final class RuneTexture extends DynamicTexture {
    RuneTexture(NativeImage image, double multiplier) {
        super(() -> "ToolVisuals rune glint", LegacyGlint.prepare(image, multiplier));
        sampler = Minecraft.getInstance().getTextureManager().getTexture(RuneTextures.SOURCE).getSampler();
    }
}
