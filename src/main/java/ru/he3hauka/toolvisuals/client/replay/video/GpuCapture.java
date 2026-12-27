package ru.he3hauka.toolvisuals.client.replay.video;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import com.mojang.renderpearl.api.buffers.GpuBuffer;

final class GpuCapture {
    private static final ReadbackPool<GpuBuffer> BUFFERS = new ReadbackPool<>(GpuBuffer::close);

    static void release() {
        BUFFERS.release();
    }

    static void copy(RenderTarget target, ClipSession.Frame frame) {
        var texture = target.getColorTexture();
        if (texture == null || texture.getFormat().blockSize() != 4) {
            frame.reject(new IOException("Unsupported framebuffer format"));
            return;
        }
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        long bytes = 4L * target.width * target.height;
        var buffer = BUFFERS.acquire(bytes, () -> device.createBuffer(() -> "ToolVisuals MP4", 9, bytes));
        try {
            encoder.copyTextureToBuffer(texture, buffer, 0L, () -> {
                try (var mapped = buffer.map(true, false)) {
                    frame.submit(mapped.data());
                } catch (RuntimeException | LinkageError error) {
                    frame.reject(error);
                } finally {
                    BUFFERS.recycle(buffer, bytes, frame.pool());
                }
            }, 0);
        } catch (RuntimeException | LinkageError error) {
            buffer.close();
            throw error;
        }
    }
}
