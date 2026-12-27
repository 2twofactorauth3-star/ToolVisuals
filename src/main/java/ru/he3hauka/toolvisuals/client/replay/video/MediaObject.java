package ru.he3hauka.toolvisuals.client.replay.video;

import com.sun.jna.Function;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Guid.GUID;
import com.sun.jna.ptr.PointerByReference;
import java.io.IOException;

final class MediaObject implements AutoCloseable {
    final Pointer address;

    MediaObject(int result, PointerByReference pointer) throws IOException {
        check(result);
        address = pointer.getValue();
        if (address == null) throw new IOException("Missing media object");
    }

    static void check(int code) throws IOException {
        if (code < 0) throw new IOException("Media Foundation HRESULT 0x" + Integer.toHexString(code));
    }

    private int invoke(int slot, Object... args) {
        var table = address.getPointer(0);
        var fn = Function.getFunction(table.getPointer((long)slot * Native.POINTER_SIZE), Function.ALT_CONVENTION);
        Object[] call = new Object[args.length + 1];
        call[0] = address;
        System.arraycopy(args, 0, call, 1, args.length);
        return fn.invokeInt(call);
    }

    void call(int slot, Object... args) throws IOException {
        check(invoke(slot, args));
    }

    void number(String key, int value) throws IOException {
        call(21, new GUID(key), value);
    }

    void pair(String key, int high, int low) throws IOException {
        call(22, new GUID(key), (long)high << 32 | Integer.toUnsignedLong(low));
    }

    void guid(String key, String value) throws IOException {
        call(24, new GUID(key), new GUID(value));
    }

    @Override public void close() {
        invoke(2);
    }
}
