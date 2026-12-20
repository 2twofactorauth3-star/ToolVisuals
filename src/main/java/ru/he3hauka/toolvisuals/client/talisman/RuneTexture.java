package ru.he3hauka.toolvisuals.client.talisman;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.lwjgl.system.MemoryUtil;

final class RuneTexture extends AbstractTexture {


    RuneTexture(NativeImage image, double multiplier) {
        try (image) {
            int w = image.getWidth(), h = image.getHeight();
            var device = RenderSystem.getDevice();
            sampler = Minecraft.getInstance().getTextureManager().getTexture(RuneTextures.SOURCE).getSampler();
            texture = device.createTexture("ToolVisuals rune glint",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA16_FLOAT, w, h, 1, 1);
            textureView = device.createTextureView(texture);
            ByteBuffer data = MemoryUtil.memAlloc(w * h * 8);
            try {
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int pixel = image.getPixel(x, y);
                        data.putShort(half(pixel >> 16, multiplier));
                        data.putShort(half(pixel >> 8, multiplier));
                        data.putShort(half(pixel, multiplier));
                        data.putShort(Float.floatToFloat16((pixel >>> 24) / 255f));
                    }
                }
                device.createCommandEncoder().writeToTexture(texture, data.flip(), 0, 0, 0, 0, w, h);
            } finally {
                MemoryUtil.memFree(data);
            }
        } catch (RuntimeException error) {
            close();
            throw error;
        }
    }

    private static short half(int channel, double strength) {
        return Float.floatToFloat16(RuneTextures.scaled(channel, strength, 1) / 255f);
    }
}
