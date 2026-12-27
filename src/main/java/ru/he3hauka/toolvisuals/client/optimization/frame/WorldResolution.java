package ru.he3hauka.toolvisuals.client.optimization.frame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import ru.he3hauka.toolvisuals.client.diagnostics.error.ClientErrors;

public final class WorldResolution {
    private static final boolean EXTERNAL = FabricLoader.getInstance().isModLoaded("iris");
    public static RenderTarget active;
    private static RenderTarget buffer;
    private static boolean failed;
    private static int actual = 100;

    public static boolean supported() {
        return !EXTERNAL && !failed;
    }

    public static int actual() {
        return actual;
    }

    public static boolean begin(RenderTarget full) {
        int percent = FramePolicy.scale();
        if (EXTERNAL || failed || active != null) return false;
        int w = full.width * percent / 100;
        int h = full.height * percent / 100;
        if (percent == 100 || w < 320 || h < 180) {
            if (buffer != null) {
                release();
                Minecraft.getInstance().levelRenderer.resize(full.width, full.height);
            }
            return false;
        }
        try {
            if (buffer == null || buffer.width != w || buffer.height != h) {
                release();
                buffer = ScaleTarget.create(full, w, h);
                Minecraft.getInstance().levelRenderer.resize(w, h);
            }
            ScaleTarget.bind(buffer);
            actual = percent;
            active = buffer;
            return true;
        } catch (RuntimeException error) {
            disable(full, error);
            return false;
        }
    }

    public static void finish(RenderTarget full) {
        active = null;
        try {
            ScaleTarget.present(buffer, full);
        } catch (RuntimeException error) {
            disable(full, error);
        }
    }

    private static void disable(RenderTarget full, RuntimeException error) {
        failed = true;
        release();
        Minecraft.getInstance().levelRenderer.resize(full.width, full.height);
        ScaleTarget.restore(full);
        ClientErrors.report("Dynamic resolution", error);
    }

    public static void release() {
        active = null;
        actual = 100;
        if (buffer != null) buffer.destroyBuffers();
        buffer = null;
    }
}
