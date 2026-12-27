using System.Diagnostics;
using System.Runtime.CompilerServices;
using System.Security.Cryptography;
using System.Text;
using ToolLauncher.Core;
using ToolLauncher.Minecraft;
using ToolLauncher.Storage;

namespace ToolLauncher;

internal sealed class LauncherEntry
{
    internal LauncherPaths? Paths { get; private set; }
    internal LauncherServices? Services { get; private set; }
    internal Mutex? Instance { get; private set; }
    internal LaunchSplash Splash { get; }
    internal Task Prepared { get; }
    internal bool Canceled => canceled;
    private volatile bool canceled;
    internal Stopwatch Clock { get; } = Stopwatch.StartNew();

    private LauncherEntry(string[] args)
    {
        Splash = LaunchSplash.Start(() => canceled = true);
        Prepared = Task.Run(() => Prepare(args));
    }

    [STAThread]
    public static int Main(string[] args)
    {
        var entry = new LauncherEntry(args);
        try { return Run(entry); }
        finally
        {
            entry.Splash.Close();
            entry.Instance?.Dispose();
        }
    }

    [MethodImpl(MethodImplOptions.NoInlining)]
    private static int Run(LauncherEntry entry)
    {
        var app = new App { Entry = entry };
        app.InitializeComponent();
        return app.Run();
    }

    private void Prepare(string[] args)
    {
        string? dataRoot = null;
        for (int i = 0; i + 1 < args.Length; i++)
            if (args[i] == "--data-root") dataRoot = Path.GetFullPath(args[++i]);
        Paths = new LauncherPaths(dataRoot);
        string identity = Convert.ToHexString(SHA256.HashData(Encoding.UTF8.GetBytes(Paths.Root.ToLowerInvariant())))[..20];
        Instance = new Mutex(false, @"Local\ToolLauncher-" + identity, out bool created);
        if (!created || canceled) return;
        Services = new LauncherServices(Paths.Root);
        Splash.Update(Services.Settings.Current.Language == "ru", true, 1);
        Services.Log.Info($"ToolLauncher {LauncherBuild.Version} started");
        _ = BundledClient.Builds();
    }
}
