using System.Diagnostics;
using System.IO.Compression;
using System.Runtime.InteropServices;
using static ToolLauncher.SplashNative;

namespace ToolLauncher;

internal sealed class SplashPanel : IDisposable
{
    private readonly nint dc, bitmap, original, bits;
    private readonly long begin = Stopwatch.GetTimestamp();
    private readonly byte[] pixels;
    private readonly int stride, baseSize, lineStart, lineSize, track, thickness, extent;
    private readonly int[] stripe;
    private Pair size;
    private int current = -1;

    public SplashPanel(int width, int height, int scale)
    {
        stride = width * 4;
        baseSize = stride * height;
        lineStart = 168 * scale / 100 * stride;
        lineSize = 32 * scale / 100 * stride;
        track = 208 * scale / 100 * stride + 44 * scale / 100 * 4;
        thickness = 4 * scale / 100;
        extent = 416 * scale / 100;
        stripe = new int[96 * scale / 100];
        for (int i = 0; i < stripe.Length; i++)
        {
            double curve = Math.Sin(Math.PI * i / stripe.Length);
            stripe[i] = unchecked((int)0xFF000000) | (229 - (int)(122 * curve)) << 16
                | (220 - (int)(165 * curve)) << 8 | (245 - (int)(26 * curve));
        }
        size = new Pair(width, height);
        pixels = new byte[baseSize + 4 * lineSize];
        using var resource = typeof(SplashPanel).Assembly.GetManifestResourceStream($"ToolLauncher.Startup.{scale}.br")
            ?? throw new InvalidDataException("Missing launcher artwork");
        using var compressed = new BrotliStream(resource, CompressionMode.Decompress);
        compressed.ReadExactly(pixels);
        var header = new Header { size = 40, width = width, height = -height, planes = 1, depth = 32 };
        dc = CreateCompatibleDC(0);
        if (dc == 0) throw new InvalidOperationException("Startup surface unavailable");
        bitmap = CreateDIBSection(dc, ref header, 0, out bits, 0, 0);
        if (bitmap == 0)
        {
            DeleteDC(dc);
            throw new InvalidOperationException("Startup bitmap unavailable");
        }
        original = SelectObject(dc, bitmap);
        Marshal.Copy(pixels, 0, bits, baseSize);
    }

    public bool Draw(nint window, int caption)
    {
        if (current != caption)
        {
            current = caption;
            int source = caption == 0 ? lineStart : baseSize + lineSize * (caption - 1);
            Marshal.Copy(pixels, source, bits + lineStart, lineSize);
        }
        var milliseconds = Stopwatch.GetElapsedTime(begin).TotalMilliseconds;
        var phase = .5 - .5 * Math.Cos(milliseconds * Math.PI / 1050);
        int start = (int)((extent - stripe.Length) * phase);
        for (int y = 0; y < thickness; y++)
        {
            int offset = track + stride * y;
            Marshal.Copy(pixels, offset, bits + offset, extent * 4);
            Marshal.Copy(stripe, 0, bits + offset + start * 4, stripe.Length);
        }
        Pair origin = default;
        uint blend = 0x01FF0000;
        return UpdateLayeredWindow(window, 0, 0, ref size, dc, ref origin, 0, ref blend, 2);
    }

    public void Dispose()
    {
        SelectObject(dc, original);
        DeleteObject(bitmap);
        DeleteDC(dc);
    }
}