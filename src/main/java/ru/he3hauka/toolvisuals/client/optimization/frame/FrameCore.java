package ru.he3hauka.toolvisuals.client.optimization.frame;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.CompletableFuture;

public final class FrameCore {
    interface Bridge extends Library {
        int tv_frame_abi();
        int tv_pixels(ByteBuffer source, long width, long height, long input,
                      Pointer destination, long outWidth, long outHeight, long output);
        int tv_summary(double[] scratch, long count, double[] result);
    }

    private static final String PATH = "/META-INF/toolvisuals/frame/toolvisuals_frame.dll";
    private static final String DIGEST = "d3d179a54056de969efd773dd6564e1314356d6fa7a11458a4420d0540f17aee";
    private static final CompletableFuture<Bridge> CORE = CompletableFuture.supplyAsync(FrameCore::load);

    private static Bridge load() {
        if (!Platform.isWindows() || !Platform.isIntel() || !Platform.is64Bit()) return null;
        try (var stream = FrameCore.class.getResourceAsStream(PATH)) {
            if (stream == null) throw new IOException("Missing frame library");
            byte[] binary = stream.readNBytes(1_048_576);
            var digest = MessageDigest.getInstance("SHA-256");
            if (!HexFormat.of().formatHex(digest.digest(binary)).equals(DIGEST))
                throw new IOException("Frame library digest mismatch");
            var directory = Files.createTempDirectory("toolvisuals-frame-");
            directory.toFile().deleteOnExit();
            var dll = directory.resolve("toolvisuals_frame.dll");
            Files.write(dll, binary, java.nio.file.StandardOpenOption.CREATE_NEW);
            dll.toFile().deleteOnExit();
            var core = Native.load(dll.toAbsolutePath().toString(), Bridge.class);
            if (core.tv_frame_abi() != 1) throw new IOException("Frame library ABI mismatch");
            return core;
        } catch (Exception | LinkageError error) {
            System.getLogger("ToolVisuals").log(System.Logger.Level.WARNING, "Using portable frame processing", error);
            return null;
        }
    }

    public static boolean available() {
        return CORE.join() != null;
    }

    public static boolean pixels(ByteBuffer source, int width, int height, Pointer destination,
                                 int outWidth, int outHeight, int length) {
        Bridge core = CORE.join();
        return core != null && source.isDirect() && source.position() == 0
                && core.tv_pixels(source, width, height, source.remaining(),
                destination, outWidth, outHeight, length) == 1;
    }

    public static double[] summarize(double[] values) {
        Bridge core = CORE.getNow(null);
        if (core == null || values.length == 0 || values.length > 32768) return null;
        double[] results = new double[7];
        return core.tv_summary(values.clone(), values.length, results) == 1 ? results : null;
    }
}
