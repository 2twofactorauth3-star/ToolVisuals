package ru.he3hauka.toolvisuals.client.replay.video;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.ArrayDeque;
import org.lwjgl.opengl.GL32;
import java.io.IOException;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

public final class GpuCapture {
    private record Pending(long fence, int id, long capacity, ClipSession.Frame frame) {}
    private static final ArrayDeque<Pending> QUEUE = new ArrayDeque<>();

    private static final ReadbackPool<Integer> BUFFERS = new ReadbackPool<>(GL15::glDeleteBuffers);

    static void release() {
        BUFFERS.release();
    }

    private static int allocate(long size) {
        int id = GL15.glGenBuffers();
        GL15.glBindBuffer(PACK, id);
        GL15.glBufferData(PACK, size, GL15.GL_STREAM_READ);
        return id;
    }

    public static void poll() {
        while (!QUEUE.isEmpty()) {
            var next = QUEUE.getFirst();
            int state = GL32.glClientWaitSync(next.fence, 0, 0);
            if (state == GL32.GL_TIMEOUT_EXPIRED) return;
            QUEUE.removeFirst();
            GL32.glDeleteSync(next.fence);
            if (state == GL32.GL_WAIT_FAILED) {
                GL15.glDeleteBuffers(next.id);
                next.frame.reject(new IOException("GPU capture wait failed"));
            } else read(next.frame, next.id, next.capacity);
        }
    }

    private static final int PACK = GL21.GL_PIXEL_PACK_BUFFER;

    static void copy(RenderTarget target, ClipSession.Frame frame) {
        int previous = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int pack = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        long capacity = 4L * target.width * target.height;
        int id = 0;
        try {
            id = BUFFERS.acquire(capacity, () -> allocate(capacity));
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
            GL15.glBindBuffer(PACK, id);
            GL11.glReadPixels(0, 0, target.width, target.height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
            long fence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            if (fence == 0) throw new IllegalStateException("Missing framebuffer fence");
            QUEUE.addLast(new Pending(fence, id, capacity, frame));
        } catch (RuntimeException | LinkageError error) {
            GL15.glDeleteBuffers(id);
            throw error;
        } finally {
            GL15.glBindBuffer(PACK, pack);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previous);
        }
    }

    private static void read(ClipSession.Frame frame, int id, long capacity) {
        int previous = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        try {
            GL15.glBindBuffer(PACK, id);
            var data = GL15.glMapBuffer(PACK, GL15.GL_READ_ONLY, capacity, null);
            if (data == null) {
                frame.reject(new IOException("Cannot map captured frame"));
                return;
            }
            try {
                frame.submit(data);
            } finally {
                GL15.glUnmapBuffer(PACK);
            }
        } catch (RuntimeException | LinkageError error) {
            frame.reject(error);
        } finally {
            GL15.glBindBuffer(PACK, previous);
            BUFFERS.recycle(id, capacity, frame.pool());
        }
    }
}
