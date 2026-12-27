using System.Diagnostics;
using System.Runtime.InteropServices;
using static ToolLauncher.SplashNative;

namespace ToolLauncher;

internal sealed class LaunchSplash
{
    private readonly Action? cancel;
    private volatile bool closed;
    private volatile int caption;
    private nint hwnd;

    private LaunchSplash(Action? cancel) => this.cancel = cancel;

    public static LaunchSplash Start(Action? cancel = null)
    {
        var splash = new LaunchSplash(cancel);
        var worker = new Thread(splash.Run) { IsBackground = true, Name = "ToolLauncher splash" };
        worker.Start();
        return splash;
    }

    public void Update(bool russian, bool light, int stage)
    {
        caption = stage == 0 ? 0 : (russian ? 2 : 0) + Math.Clamp(stage, 1, 2);
    }

    public void Close()
    {
        closed = true;
        var handle = Volatile.Read(ref hwnd);
        if (handle != 0) PostMessage(handle, Wake, 0, 0);
    }

    private void Run()
    {
        if (closed) return;
        try
        {
            var module = GetModuleHandle(null);
            WindowProc callback = Handle;
            var cls = new WindowClass
            {
                instance = module,
                name = "ToolLauncher.Startup",
                procedure = Marshal.GetFunctionPointerForDelegate(callback),
                cursor = LoadCursor(0, 32512)
            };
            if (RegisterClass(ref cls) == 0) return;
            try
            {
                Show(module, cls.name);
            }
            finally
            {
                var old = Interlocked.Exchange(ref hwnd, 0);
                if (old != 0) DestroyWindow(old);
                UnregisterClass(cls.name, module);
                GC.KeepAlive(callback);
            }
        }
        catch (Exception error)
        {
            Trace.TraceWarning("Startup artwork unavailable: {0}", error.Message);
        }
    }

    private nint Handle(nint window, uint message, nuint w, nint l)
    {
        if (message == 0x10)
        {
            if (!closed && cancel != null)
            {
                closed = true;
                try { cancel(); }
                catch (Exception error) { Trace.TraceWarning("Startup cancellation: {0}", error.Message); }
            }
            return 0;
        }
        if (message == 0x84) return 2;
        return DefWindowProc(window, message, w, l);
    }

    private void Show(nint module, string name)
    {
        int dpi = (int)GetDpiForSystem();
        int scale = Math.Clamp((dpi + 12) / 24 * 25, 100, 300);
        if (scale is 225 or 275) scale -= 25;
        int width = 504 * scale / 100;
        int height = 256 * scale / 100;
        int x = (GetSystemMetrics(0) - width) / 2;
        int y = (GetSystemMetrics(1) - height) / 2;
        hwnd = CreateWindowEx(0x80080, name, "ToolLauncher", 0x80000000,
            x, y, width, height, 0, 0, module, 0);
        if (hwnd == 0 || closed) return;
        using var panel = new SplashPanel(width, height, scale);
        if (closed || !panel.Draw(hwnd, caption)) return;
        ShowWindow(hwnd, 5);
        if (SetTimer(hwnd, 1, 25, 0) == 0) return;
        while (!closed && GetMessage(out var msg, 0, 0, 0) > 0)
        {
            if (msg.id == 0x113)
            {
                if (!panel.Draw(hwnd, caption)) return;
            }
            else DispatchMessage(ref msg);
        }
    }
}