package ru.he3hauka.toolvisuals.client.replay.video;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.Ole32;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;
import java.io.IOException;
import java.nio.file.Path;

import static ru.he3hauka.toolvisuals.client.replay.video.MediaObject.check;

final class WindowsVideo implements VideoEncoder {
    interface Platform extends StdCallLibrary {
        int MFStartup(int version, int flags);
        int MFShutdown();
        int MFCreateAttributes(PointerByReference output, int capacity);
        int MFCreateMediaType(PointerByReference output);
        int MFCreateMemoryBuffer(int bytes, PointerByReference output);
        int MFCreateSample(PointerByReference output);
    }

    interface Writer extends StdCallLibrary {
        int MFCreateSinkWriterFromURL(WString uri, Pointer stream, Pointer attributes, PointerByReference output);
    }

    private final ClipFormat format;
    private final ClipPixels converter;
    private final Platform mf = Native.load("mfplat", Platform.class);
    private final Writer factory = Native.load("mfreadwrite", Writer.class);
    private MediaObject writer;
    private int stream;
    private boolean started;

    WindowsVideo(Path path, ClipFormat format) throws IOException {
        this.format = format;
        converter = new ClipPixels(format);
        check(Ole32.INSTANCE.CoInitializeEx(null, 0).intValue());
        boolean ready = false;
        try {
            check(mf.MFStartup(0x20070, 0));
            started = true;
            open(path);
            ready = true;
        } finally {
            if (!ready) release();
        }
    }

    private void open(Path path) throws IOException {
        var output = new PointerByReference();
        try (var config = new MediaObject(mf.MFCreateAttributes(output, 2), output)) {
            config.number("a634a91c-822b-41b9-a494-4de4643612b0", 1);
            var file = new WString(path.toAbsolutePath().toString());
            writer = new MediaObject(factory.MFCreateSinkWriterFromURL(file, null, config.address, output), output);
        }
        try (var compressed = type(true); var raw = type(false)) {
            var index = new IntByReference();
            writer.call(3, compressed.address, index);
            stream = index.getValue();
            writer.call(4, stream, raw.address, null);
            writer.call(5);
        }
    }

    private MediaObject type(boolean compressed) throws IOException {
        var pointer = new PointerByReference();
        var type = new MediaObject(mf.MFCreateMediaType(pointer), pointer);
        try {
            type.guid("48eba18e-f8c9-4687-bf11-0a74c9f96a8f", "73646976-0000-0010-8000-00aa00389b71");
            type.guid("f7e34c9a-42e8-4714-b74b-cb29d72c35e5", compressed
                    ? "34363248-0000-0010-8000-00aa00389b71" : "00000016-0000-0010-8000-00aa00389b71");
            type.number("e2724bb8-e676-4806-b4b2-a8d6efb44ccd", 2);
            type.pair("1652c33d-d6b2-4012-b834-72030849a37d", format.width(), format.height());
            type.pair("c459a2e8-3d2c-4e44-b132-fee5156c7bb0", format.fps(), 1);
            type.pair("c6376a1e-8d0a-4027-be45-6d9a0ad39bb6", 1, 1);
            if (compressed) {
                type.number("20332624-fb0d-4d9e-bd0d-cbf6786c102e", format.bitrate());
                type.number("ad76a80b-2d5c-4e0b-b375-64e520137036", 100);
            } else {
                type.number("644b4e48-1e02-4516-b0eb-c01ca9d49ac6", format.width() * 4);
            }
            return type;
        } catch (IOException | RuntimeException error) {
            type.close();
            throw error;
        }
    }

    @Override public void write(java.nio.ByteBuffer pixels, int width, int height, long index, long frames) throws IOException {
        var pointer = new PointerByReference();
        int length = format.width() * format.height() * 4;
        try (var buffer = new MediaObject(mf.MFCreateMemoryBuffer(length, pointer), pointer);
             var sample = new MediaObject(mf.MFCreateSample(pointer), pointer)) {
            buffer.call(3, pointer, null, null);
            try {
                converter.convert(pixels, width, height, pointer.getValue(), length);
            } finally {
                buffer.call(4);
            }
            buffer.call(6, length);
            sample.call(42, buffer.address);
            long start = format.timestamp(index);
            sample.call(36, start);
            sample.call(38, format.timestamp(index + frames) - start);
            writer.call(6, stream, sample.address);
        }
    }

    private void release() {
        if (writer != null) writer.close();
        if (started) mf.MFShutdown();
        Ole32.INSTANCE.CoUninitialize();
    }

    @Override public void close() throws IOException {
        try {
            writer.call(11);
        } finally {
            release();
        }
    }
}
