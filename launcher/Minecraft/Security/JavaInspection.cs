using System.Collections.Concurrent;
using ToolLauncher.Minecraft.Runtime;
using ToolLauncher.Storage;

namespace ToolLauncher.Minecraft.Security;

internal sealed class JavaInspection(JavaRuntime runtime, LauncherSettings settings, CancellationToken token)
{
    internal sealed record Installation(GameTarget Target, string Path, JavaSecurityInfo Information, string Identity);
    private sealed record Probe(int Major, JavaSecurityInfo Security, long LastWrite);

    private readonly ConcurrentDictionary<string, Lazy<Task<Probe>>> probes = new(StringComparer.OrdinalIgnoreCase);

    internal async Task<Installation?> InspectAsync(GameTarget target)
    {
        string? path = await runtime.FindInstalledAsync(target, settings, token, MajorAsync).ConfigureAwait(false);
        if (path == null) return null;
        var probe = await ReadAsync(path).ConfigureAwait(false);
        if (File.GetLastWriteTimeUtc(path).Ticks != probe.LastWrite)
            throw new IOException("Java changed during inspection");
        string identity = path + "\n" + probe.Security.Version + "\n" + probe.LastWrite;
        return new(target, path, probe.Security, identity);
    }

    private async Task<int> MajorAsync(string path, CancellationToken cancellation)
    {
        cancellation.ThrowIfCancellationRequested();
        return (await ReadAsync(path).ConfigureAwait(false)).Major;
    }

    private Task<Probe> ReadAsync(string path)
        => probes.GetOrAdd(Path.GetFullPath(path), file => new Lazy<Task<Probe>>(() => InspectFileAsync(file))).Value;

    private async Task<Probe> InspectFileAsync(string path)
    {
        var modified = File.GetLastWriteTimeUtc(path).Ticks;
        var result = await JavaProcess.RunAsync(path, ["-XshowSettings:properties", "-version"], token).ConfigureAwait(false);
        return new(JavaRuntime.Major(result), JavaSecurityInfo.Parse(result.Output), modified);
    }
}
