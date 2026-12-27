package ru.he3hauka.toolvisuals.client.replay.video;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;

final class GpuCapture {
    static void copy(RenderTarget target, ClipSession.Frame frame) {
        var texture = target.getColorTexture();
        if (texture == null || texture.getFormat().pixelSize() != 4) {
            frame.reject(new IOException("Unsupported framebuffer format"));
            return;
        }
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        var buffer = device.createBuffer(() -> "ToolVisuals MP4", 9, 4L * target.width * target.height);
        try {
            encoder.copyTextureToBuffer(texture, buffer, 0L, () -> {
                try (buffer; var mapped = encoder.mapBuffer(buffer, true, false)) {
                    frame.submit(mapped.data());
                } catch (RuntimeException | LinkageError error) {
                    frame.reject(error);
                }
            }, 0);
        } catch (RuntimeException | LinkageError error) {
            buffer.close();
            throw error;
        }
    }
}
