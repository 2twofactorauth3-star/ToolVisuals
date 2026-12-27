using System.Runtime.InteropServices;

namespace ToolLauncher;

internal static class SplashNative
{
    internal const uint Wake = 0x8001;
    internal delegate nint WindowProc(nint window, uint message, nuint w, nint l);

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    internal struct WindowClass
    {
        public uint style;
        public nint procedure;
        public int classExtra, windowExtra;
        public nint instance, icon, cursor, background;
        public string? menu;
        public string name;
    }

    [StructLayout(LayoutKind.Sequential)]
    internal struct Message
    {
        public nint window;
        public uint id;
        public nuint w;
        public nint l;
        public uint time;
        public int x, y;
        public uint reserved;
    }

    [StructLayout(LayoutKind.Sequential)]
    internal struct Pair(int a, int b)
    {
        public int x = a;
        public int y = b;
    }

    [StructLayout(LayoutKind.Sequential)]
    internal struct Header
    {
        public uint size;
        public int width, height;
        public ushort planes, depth;
        public uint compression, imageSize;
        public int xDpi, yDpi;
        public uint colors, important;
    }

    [DllImport("kernel32", CharSet = CharSet.Unicode)]
    internal static extern nint GetModuleHandle(string? name);
    [DllImport("user32", CharSet = CharSet.Unicode)]
    internal static extern ushort RegisterClass(ref WindowClass cls);
    [DllImport("user32", CharSet = CharSet.Unicode)]
    internal static extern bool UnregisterClass(string name, nint instance);
    [DllImport("user32", CharSet = CharSet.Unicode)]
    internal static extern nint CreateWindowEx(uint extended, string name, string title, uint style,
        int x, int y, int width, int height, nint parent, nint menu, nint module, nint data);
    [DllImport("user32", CharSet = CharSet.Unicode)]
    internal static extern nint DefWindowProc(nint window, uint id, nuint w, nint l);
    [DllImport("user32", CharSet = CharSet.Unicode)]
    internal static extern nint DispatchMessage(ref Message msg);
    [DllImport("user32", CharSet = CharSet.Unicode)]
    internal static extern int GetMessage(out Message msg, nint window, uint start, uint end);
    [DllImport("user32", CharSet = CharSet.Unicode)]
    internal static extern bool PostMessage(nint window, uint id, nuint w, nint l);
    [DllImport("user32", CharSet = CharSet.Unicode)]
    internal static extern nint LoadCursor(nint module, nint name);
    [DllImport("user32")]
    internal static extern bool DestroyWindow(nint window);
    [DllImport("user32")]
    internal static extern bool ShowWindow(nint window, int command);
    [DllImport("user32")]
    internal static extern nuint SetTimer(nint window, nuint id, uint interval, nint callback);
    [DllImport("user32")]
    internal static extern int GetSystemMetrics(int index);
    [DllImport("user32")]
    internal static extern uint GetDpiForSystem();
    [DllImport("user32")]
    internal static extern bool UpdateLayeredWindow(nint window, nint target, nint position, ref Pair size,
        nint source, ref Pair origin, uint color, ref uint alpha, uint flags);
    [DllImport("gdi32")]
    internal static extern nint CreateCompatibleDC(nint reference);
    [DllImport("gdi32")]
    internal static extern nint CreateDIBSection(nint dc, ref Header header, uint usage, out nint bits, nint file, uint offset);
    [DllImport("gdi32")]
    internal static extern nint SelectObject(nint dc, nint bitmap);
    [DllImport("gdi32")]
    internal static extern bool DeleteObject(nint bitmap);
    [DllImport("gdi32")]
    internal static extern bool DeleteDC(nint dc);
}